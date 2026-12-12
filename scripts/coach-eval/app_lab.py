"""Run the separate Repknot lab app on a disposable synthetic emulator only."""
from datetime import datetime, timezone, timedelta
import http.client
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import re
import subprocess
import threading
import time
import unittest
import uuid
from xml.etree import ElementTree

from android_transport import adb, relay
from database import A, HERE, LATEST, PRIOR
from evidence import _window
from transport import REST, TransportTest, service

APP = 'com.repknot.app.coachlab'
ANDROID = HERE.parents[1] / 'android'


def seed(sql, subject):
    # Only the validated UUID comes from the signup response. All other inputs are synthetic.
    owner = str(uuid.UUID(subject))
    today = datetime.now(timezone.utc).date()
    start = int(datetime.combine(today, datetime.min.time(), timezone.utc).timestamp())
    claims = json.dumps(dict(sub=owner, role='authenticated'))
    prefix = f"set session authorization authenticated; set request.jwt.claims = '{claims}';\n"
    exercise = '30000000-0000-4000-a000-000000000001'
    lift = dict(exercise='example', sets=2, reps=[5, 8], unit='kg')
    program = dict(format=1, program='sample', name='Sample', version=1, starts_on=str(today),
                   sequence=['full'], workouts=[dict(key='full', name='Full body', exercises=[lift])])
    sql(prefix + f"""
        insert into exercises(id,slug,name,default_unit) values ('{exercise}','example','Cable row','kg');
        select publish_program('{json.dumps(program)}',true);
    """)
    for key, ago, reps in [(PRIOR, 5, 4), (LATEST, 0, 6)]:
        payload = dict(id=key, title='Sample', performed_on=str(today - timedelta(days=ago)),
                       exercises=[dict(exercise='example', planned_sets=1,
                                       sets=[dict(unit='kg', load=23, reps=reps)])])
        sql(prefix + f"select push_session('{json.dumps(payload)}',1,null)")
    rows = json.loads(sql(prefix + 'select json_agg(s) from workout_sessions s'))
    fixture = ANDROID / 'data/src/test/resources/coach-db-v1.json'
    proposal = json.loads(fixture.read_text().replace(A, owner))
    request = proposal['request']
    request.update(revision=_window(rows, today)[0], issued=start, expires=start + 86400)
    ticket = request['requestId']
    frame = json.dumps(proposal, separators=(',', ':'))
    sql(prefix + f"""
        insert into coach_requests(request_id,body) values ('{ticket}','{json.dumps(request)}');
        insert into coach_results(request_id,frame) values ('{ticket}','{frame}');
    """)


class Gateway(BaseHTTPRequestHandler):
    # The SDK expects both services on one origin. Never log headers, bodies or query strings.
    def log_message(self, *args):
        pass

    def forward(self):
        if self.server.offline:
            return self.send_error(503)
        if self.path.startswith('/auth/v1/'):
            port, path = self.server.auth, self.path.removeprefix('/auth/v1')
        elif self.path.startswith('/rest/v1/'):
            port, path = self.server.rest, self.path.removeprefix('/rest/v1')
        else:
            return self.send_error(404)
        body = self.rfile.read(int(self.headers.get('Content-Length', 0)))
        headers = {k: v for k, v in self.headers.items()
                   if k.lower() in ('content-type', 'authorization', 'prefer', 'accept')}
        conn = http.client.HTTPConnection('127.0.0.1', int(port), timeout=10)
        try:
            conn.request(self.command, path, body, headers)
            response = conn.getresponse()
            data = response.read()
            if path.split('?')[0] == '/signup' and response.status == 200:
                seed(self.server.sql, json.loads(data)['user']['id'])
            if path.split('?')[0] == '/coach_inbox' and response.status == 200:
                self.server.fetched.set()
            self.send_response(response.status)
            self.send_header('Content-Type', response.getheader('Content-Type', 'application/json'))
            self.send_header('Content-Length', str(len(data)))
            self.end_headers()
            self.wfile.write(data)
        finally:
            conn.close()

    do_GET = do_POST = forward


def launch():
    adb('shell', 'am', 'force-stop', APP)
    adb('shell', 'am', 'start', '-W', '-n', APP + '/com.repknot.app.MainActivity')


def screen(label, *, absent=None, tap=False):
    for _ in range(9):
        xml = adb('exec-out', 'uiautomator', 'dump', '/dev/tty')
        if '</hierarchy>' not in xml:
            continue
        nodes = ElementTree.fromstring(xml.split('</hierarchy>')[0] + '</hierarchy>')
        texts = {n.get('text'): n for n in nodes.iter('node')}
        if label in texts and absent not in texts:
            if tap:
                x, y, right, bottom = map(int, re.findall(r'\d+', texts[label].get('bounds')))
                adb('shell', 'input', 'tap', str((x + right) // 2), str((y + bottom) // 2))
            return
        time.sleep(.3)
    raise AssertionError('Expected lab screen: ' + label)


class LabTest(TransportTest):
    def test_home(self):
        self.assertEqual('Repknot_API36', adb('emu', 'avd', 'name').splitlines()[0])
        self.assertFalse(adb('shell', 'pm', 'list', 'packages', APP))
        with ThreadingHTTPServer(('127.0.0.1', 0), Gateway) as gateway:
            subprocess.run(['./gradlew', '--offline', '--quiet', ':app:assembleCoachLab',
                            f'-PcoachLabPort={gateway.server_port}'], cwd=ANDROID, check=True, timeout=120)
            apk = ANDROID / 'app/build/outputs/apk/coachLab/app-coachLab.apk'
            for dismiss in (True, False):
                with self.subTest(dismiss=dismiss):
                    self.assertIn('Success', adb('install', str(apk), timeout=45))
                    try:
                        self.exercise(gateway, dismiss)
                    finally:
                        self.assertIn('Success', adb('uninstall', APP, timeout=30))

    def exercise(self, gateway, dismiss):
        with self.stack() as (db, rest, sql), service(db, REST, rest):
            self.ready(3000, '/')
            with relay(self.pid, 9999) as gateway.auth, relay(self.pid, 3000) as gateway.rest:
                gateway.sql, gateway.offline, gateway.fetched = sql, False, threading.Event()
                thread = threading.Thread(target=gateway.serve_forever)
                thread.start()
                try:
                    launch()
                    screen('Start demo', tap=True)
                    screen('Cable row · Up')
                    self.assertTrue(gateway.fetched.is_set())
                    if dismiss:
                        gateway.offline = True
                        launch()
                        screen('Cable row · Up')
                        screen('Dismiss observation', tap=True)
                        screen('No current observation', absent='Cable row · Up')
                        # The optional local history view is independent of the dismissed inbox result.
                        screen('Review recent workouts', tap=True)
                        screen('Workout comparison')
                        screen('Cable row · Up')
                        screen('Close', tap=True)
                        screen('No current observation', absent='Cable row · Up')
                        gateway.offline = False
                        launch()
                        screen('Full body', absent='Cable row · Up')
                        screen('No current observation', absent='Cable row · Up')
                    screen('Sign out', tap=True)
                    screen('Demo signed out', absent='Cable row · Up')
                    screen('Review recent workouts', tap=True)
                    screen('Sign in with this phone’s workout account to review.', absent='Cable row · Up')
                    screen('Close', tap=True)
                    self.assertEqual('0', sql('select count(*) from auth.sessions'))
                    launch()
                    screen('Demo signed out', absent='Cable row · Up')
                finally:
                    gateway.shutdown()
                    thread.join()


if __name__ == '__main__':
    unittest.main(verbosity=2)
