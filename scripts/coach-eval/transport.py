"""Explicit synthetic HTTP replay. No linked project, host ports or saved credentials."""
from contextlib import contextmanager
import json
import secrets
import time
import unittest

from database import A, DAY, HERE, LATEST, PRIOR, migrate, podman, postgres
from evidence import _window

# Supabase Auth v2.177.0 and PostgREST v12.2.12. PostgreSQL owns the network namespace.
AUTH = 'docker.io/supabase/gotrue@sha256:0c262721126928680835a4b075d6763ab15de57c578ecbf680136539c21fd536'
REST = 'docker.io/postgrest/postgrest@sha256:be3b6ab31a94e3e89f08edad40be0234ae0951e3297f2043d797c219165f5afa'

# Pass credentials only through stdin. No redirects, proxy settings or network outside loopback.
CLIENT = '''
import http.client, json, socket, sys
if {name for _, name in socket.if_nameindex()} != {'lo'}:
    raise SystemExit('Expected a private loopback namespace')
port, path, token, body = json.load(sys.stdin)
headers = {'Content-Type': 'application/json'}
if token:
    headers['Authorization'] = 'Bearer ' + token
conn = http.client.HTTPConnection('127.0.0.1', port, timeout=5)
try:
    conn.request('GET' if body is None else 'POST', path,
                 None if body is None else json.dumps(body), headers)
    response = conn.getresponse()
    data = response.read()
    print(json.dumps([response.status, json.loads(data) if data else None]))
except ConnectionRefusedError:
    print('[0, null]')
'''


@contextmanager
def service(db, image, env):
    container = podman('run', '--detach', '--rm', '--timeout=150', '--pull=missing',
                       '--network=container:' + db, '--image-volume=ignore', '--log-driver=none',
                       '--env-file=/dev/stdin', image, timeout=90,
                       data=''.join(f'{key}={value}\n' for key, value in env.items()))
    try:
        yield
    finally:
        podman('rm', '--force', '--ignore', '--time=1', container)


class TransportTest(unittest.TestCase):
    def call(self, port, path, token=None, body=None, expected=200):
        raw = podman('unshare', 'nsenter', '-t', self.pid, '-n', 'python3', '-I', '-c', CLIENT,
                     data=json.dumps([port, path, token, body]))
        status, result = json.loads(raw)
        if status != expected:
            code = result.get('code') if isinstance(result, dict) else None
            self.fail(f'{path.split("?")[0]}: expected HTTP {expected}, got {status}, code {code}')
        return result

    def ready(self, port, path):
        for _ in range(30):
            try:
                self.call(port, path)
                return
            except AssertionError:
                time.sleep(.2)
        self.call(port, path)

    def signup(self, name):
        credentials = dict(email=f'{name}@example.invalid', password=secrets.token_urlsafe(32))
        self.call(9999, '/signup', body=credentials)
        return self.call(9999, '/token?grant_type=password', body=credentials)

    def upload(self, token, key, reps, local=1, base=None):
        payload = dict(id=key, title='Example', performed_on='2025-03-04' if key == PRIOR else DAY.isoformat(),
                       exercises=[dict(exercise='example', planned_sets=1,
                                       sets=[dict(unit='kg', load=23, reps=reps)])])
        return self.call(3000, '/rpc/push_session', token,
                         dict(payload=payload, local_revision=local, base_revision=base))['status']

    @contextmanager
    def stack(self):
        secret = secrets.token_hex(32)
        auth = dict(GOTRUE_API_HOST='127.0.0.1', GOTRUE_API_PORT=9999,
                    API_EXTERNAL_URL='http://127.0.0.1:9999', GOTRUE_SITE_URL='http://127.0.0.1:9999',
                    GOTRUE_DB_DRIVER='postgres', GOTRUE_DB_DATABASE_URL='postgres://auth_admin@127.0.0.1/postgres?sslmode=disable',
                    GOTRUE_DB_NAMESPACE='auth', GOTRUE_JWT_SECRET=secret, GOTRUE_JWT_AUD='authenticated',
                    GOTRUE_JWT_DEFAULT_GROUP_NAME='authenticated', GOTRUE_EXTERNAL_EMAIL_ENABLED='true',
                    GOTRUE_MAILER_AUTOCONFIRM='true')
        rest = dict(PGRST_DB_URI='postgres://authenticator@127.0.0.1/postgres?sslmode=disable',
                    PGRST_DB_ANON_ROLE='anon', PGRST_JWT_SECRET=secret, PGRST_JWT_AUD='authenticated',
                    PGRST_SERVER_HOST='127.0.0.1', PGRST_SERVER_PORT=3000)
        with postgres(private_loopback=True) as (db, sql):
            self.pid = podman('inspect', '--format', '{{.State.Pid}}', db)
            sql('create role auth_admin login; create schema auth authorization auth_admin; '
                'alter role auth_admin set search_path = auth;')
            with service(db, AUTH, auth):
                self.ready(9999, '/health')
                migrate(sql)
                sql((HERE / 'mailbox.sql').read_text())
                sql('create role authenticator login noinherit; grant anon, authenticated to authenticator;')
                yield db, rest, sql


class LocalApiTest(TransportTest):
    def test_authenticated_delivery(self):
        with self.stack() as (db, rest, _):
            first, second = self.signup('first'), self.signup('second')
            owner = first['user']['id']
            self.assertNotEqual(owner, second['user']['id'])
            with self.subTest('delivery and reconnect'):
                token, other = first['access_token'], second['access_token']
                # Only the account varies. Verify revision and the entire response against
                # the same synthetic contract exercised by the Android receiver.
                fixture = HERE.parents[1] / 'android/data/src/test/resources/coach-inbox-v1.json'
                pending, delivered, withdrawn = json.loads(fixture.read_text().replace(A, owner))
                ticket = dict(request_id=pending['request_id'])
                inbox = '/coach_inbox?request_id=eq.' + pending['request_id']
                history = '/workout_sessions?select=id,performed_on,revision'
                with service(db, REST, rest):
                    self.ready(3000, '/')
                    self.call(3000, inbox, expected=401)
                    self.call(3000, '/exercises', token, dict(id='30000000-0000-4000-a000-000000000001',
                              slug='example', name='Example', default_unit='kg'), 201)
                    self.assertEqual('applied', self.upload(token, PRIOR, 4))
                    self.assertEqual('applied', self.upload(token, LATEST, 6))
                    rows = self.call(3000, history, token)
                    self.assertEqual(pending['body']['revision'], _window(rows, DAY)[0])
                    self.assertEqual([], self.call(3000, history, other))
                    self.call(3000, '/coach_requests', token, dict(ticket, body=pending['body']), 201)
                    self.assertEqual([pending], self.call(3000, inbox, token))
                    self.call(3000, '/coach_results', token, dict(ticket, frame=delivered['frame']), 201)
                    self.assertEqual([delivered], self.call(3000, inbox, token))
                    self.assertEqual([], self.call(3000, inbox, other))
                    self.call(3000, '/coach_withdrawals', other, ticket, 403)
                    self.call(3000, '/coach_results', other, dict(ticket, frame=delivered['frame']), 403)

                # Take down the API, not the backing store or authentication service.
                self.call(3000, inbox, token, expected=0)
                renewed = self.call(9999, '/token?grant_type=refresh_token',
                                    body=dict(refresh_token=first['refresh_token']))
                self.assertEqual(owner, renewed['user']['id'])
                token = renewed['access_token']
                with service(db, REST, rest):
                    self.ready(3000, '/')
                    self.assertEqual([delivered], self.call(3000, inbox, token))
                    self.assertEqual('replay', self.upload(token, LATEST, 6))
                    self.call(3000, '/coach_withdrawals', token, ticket, 201)
                    self.assertEqual([withdrawn], self.call(3000, inbox, token))
                    self.assertEqual([], self.call(3000, inbox, other))
                    self.call(3000, '/coach_results', token, dict(ticket, frame=delivered['frame']), 409)
                    self.assertEqual('applied', self.upload(token, LATEST, 5, local=2, base=3))
                    self.assertNotEqual(pending['body']['revision'], _window(self.call(3000, history, token), DAY)[0])
                    self.assertEqual([withdrawn], self.call(3000, inbox, token))
                    self.call(9999, '/logout', token, {}, 204)
                    self.call(9999, '/token?grant_type=refresh_token',
                              body=dict(refresh_token=renewed['refresh_token']), expected=400)


if __name__ == '__main__':
    unittest.main(verbosity=2)
