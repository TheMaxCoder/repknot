"""Explicit local PostgreSQL replay. No database URL, host mount, ports or credentials."""
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from datetime import date
import json
from pathlib import Path
import subprocess
import time
import unittest

from assessment import Guidance, Snapshot, assess
from evidence import _window


HERE = Path(__file__).resolve().parent
MIGRATIONS = HERE.parents[1] / "supabase/migrations"
IMAGE = "docker.io/library/postgres@sha256:a47ffc115cc828d446c940effea9911ff81d845434449b821e260fbeab6bbf11"
A = "00000000-0000-4000-a000-000000000001"
B = "00000000-0000-4000-a000-000000000002"
PRIOR = "10000000-0000-4000-a000-000000000001"
LATEST = "10000000-0000-4000-a000-000000000002"
DAY = date(2025, 3, 9)

# Minimal emulation of the roles and subject supplied by the API. No login server.
BOOTSTRAP = f"""
create schema auth;
create table auth.users(id uuid primary key);
insert into auth.users values ('{A}'), ('{B}');
create function auth.uid() returns uuid language sql stable as $$
  select (current_setting('request.jwt.claims', true)::jsonb ->> 'sub')::uuid
$$;
"""

ROLES = """
create role anon nologin;
create role authenticated nologin;
grant usage on schema auth to anon, authenticated;
"""


def podman(*args, data=None, timeout=30):
    return subprocess.run(["podman", *args], input=data, stdout=subprocess.PIPE, text=True,
                          check=True, timeout=timeout).stdout.strip()


@contextmanager
def postgres(*, private_loopback=False):
    if podman("info", "--format", "{{.Host.Security.Rootless}}") != "true":
        raise RuntimeError("Use rootless Podman")
    # The optional loopback is inside the isolated container namespace, never the host.
    listen = "127.0.0.1" if private_loopback else ""
    container = podman("run", "--rm", "-d", "--timeout=180", "--pull=missing", "--network=none",
                       "--image-volume=ignore", "--tmpfs=/var/lib/postgresql/data:rw,size=256m",
                       "-e", "POSTGRES_HOST_AUTH_METHOD=trust", IMAGE,
                       "postgres", "-c", f"listen_addresses={listen}", timeout=150)
    try:
        for _ in range(80):
            # Wait for the final server rather than initdb's temporary socket.
            if podman("exec", container, "cat", "/proc/1/comm") == "postgres":
                if podman("exec", container, "sh", "-c", "pg_isready -q && echo ready || true") == "ready":
                    break
            time.sleep(.25)
        else:
            raise RuntimeError("Disposable PostgreSQL failed to start")

        def sql(statement, owner=None):
            if owner is not None:
                if owner not in (A, B):
                    raise ValueError("Unknown synthetic account")
                claims = json.dumps(dict(sub=owner, role="authenticated"))
                statement = f"set session authorization authenticated; set request.jwt.claims = '{claims}';\n" + statement
            return podman("exec", "-i", container, "psql", "-XqAt", "-v", "ON_ERROR_STOP=1",
                          "-U", "postgres", "-d", "postgres", data=statement)

        yield container, sql
    finally:
        podman("rm", "--force", "--ignore", container)


def migrate(sql):
    sql(ROLES)
    # Emulate the managed Realtime surface only inside the disposable server.
    sql("""
        create schema realtime;
        create table realtime.messages(topic text, extension text, payload jsonb, private boolean);
        alter table realtime.messages enable row level security;
        grant usage on schema realtime to authenticated;
        grant select on realtime.messages to authenticated;
        create function realtime.topic() returns text language sql as $$
          select current_setting('realtime.topic', true)
        $$;
        create function realtime.send(jsonb,text,text,boolean) returns void language sql as $$
          insert into realtime.messages values ($3,'broadcast',$1,$4)
        $$;
    """)
    for path in sorted(MIGRATIONS.glob("*.sql")):
        sql(path.read_text())


@contextmanager
def database():
    with postgres() as (_, sql):
        sql(BOOTSTRAP)
        migrate(sql)
        yield sql


def push(sql, key, reps, local=1, base=None, owner=A):
    payload = dict(id=key, title="Example", performed_on="2025-03-04" if key == PRIOR else DAY.isoformat(),
                   exercises=[dict(exercise="example", planned_sets=1, sets=[dict(unit="kg", load=23, reps=reps)])])
    return json.loads(sql(f"select push_session('{json.dumps(payload)}', {local}, {base or 'null'});", owner))


def project(sql, between=None):
    inventory = (HERE / "inventory.sql").read_text()
    before = json.loads(sql(inventory, A))
    rows = json.loads(sql((HERE / "sessions.sql").read_text(), A))
    if between:
        between()
    after = json.loads(sql(inventory, A))
    batch = dict(owner=A, rows=rows, before=before, after=after)
    result = subprocess.run(["deno", "run", "--cached-only", "--no-prompt", "refresh-replay.ts"], cwd=HERE,
                            input=json.dumps([batch]), text=True, stdout=subprocess.PIPE, check=True, timeout=15)
    return json.loads(result.stdout)[0]


def seed(sql):
    sql("insert into exercises(id,slug,name,default_unit) values "
        "('30000000-0000-4000-a000-000000000001','example','Example','kg');", A)
    for key, reps in [(PRIOR, 4), (LATEST, 6)]:
        if push(sql, key, reps)["status"] != "applied":
            raise RuntimeError("Initial upload failed")


def snapshot(views):
    rows = views["evidence"]
    digest, _ = _window(rows, DAY)
    request = dict(version=1, account=A, workout=LATEST, revision=digest,
                   requestId="20000000-0000-4000-a000-000000000001", issued=100, expires=200)
    return Snapshot(A, DAY, request, rows, Guidance("Show only an observation", "Maintain performance"), 110)


class DatabaseTest(unittest.TestCase):
    def test_rest_targets_survive_legacy_writers_and_do_not_spread(self):
        with database() as sql:
            seed(sql)
            lift = dict(unit='kg', load=23, reps=5, logged_at='2025-03-09T09:00:00Z',
                        id='90000000-0000-4000-a000-000000000001', rest_target_s=150, rest_extra_s=30)
            payload = dict(id=LATEST, title='Example', performed_on=DAY.isoformat(),
                           exercises=[dict(exercise='example', sets=[lift, dict(unit='kg', load=23, reps=4)])])
            def submit(revision):
                base = int(sql(f"select revision from workout_sessions where id='{LATEST}'", A))
                reply = json.loads(sql(f"select push_session('{json.dumps(payload)}',{revision},{base})", A))
                self.assertEqual('applied', reply['status'])
                return reply['session']['exercises'][0]['sets']
            timed, unknown = submit(2)
            self.assertEqual((150, 30), (timed['rest_target_s'], timed['rest_extra_s']))
            self.assertIsNone(unknown['rest_target_s'])
            for field in ('logged_at', 'rest_target_s', 'rest_extra_s'):
                del lift[field]
            old, new = submit(3)
            for field in ('logged_at', 'rest_target_s', 'rest_extra_s'):
                self.assertEqual(timed[field], old[field])
                self.assertIsNone(new[field])
            lift.update(rest_target_s=120, rest_extra_s=0)
            updated, _ = submit(4)
            self.assertEqual((120, 0), (updated['rest_target_s'], updated['rest_extra_s']))
            self.assertEqual('0', sql('select count(*) from session_sets where rest_target_s is not null', B))

    def test_private_workout_signal(self):
        with database() as sql:
            seed(sql)
            self.assertEqual(sql("select count(*) from realtime.messages"), "2")
            query = f"set realtime.topic = 'workout:{A}'; select count(*) from realtime.messages"
            self.assertEqual(sql(query + " where private and payload = '{}'::jsonb", A), "2")
            self.assertEqual(sql(query, B), "0")
            self.assertEqual(sql(query.replace(A, B), A), "0")
            self.assertEqual(sql("select has_function_privilege('authenticated', "
                                 "'public.signal_workout_change()', 'execute')"), "f")
            sql("update workout_sessions set title='edited';")
            self.assertEqual(sql(query, A), "3")
            sql("create or replace function realtime.send(jsonb,text,text,boolean) "
                "returns void language plpgsql as $$ begin raise exception 'offline'; end $$")
            sql("update workout_sessions set title='retained';", A)
            self.assertEqual(sql("select count(*) from workout_sessions where title='retained'", A), "2")


    def test_immutable_owner_mailbox_and_terminal_withdrawal(self):
        with database() as sql:
            sql((HERE / "mailbox.sql").read_text())
            seed(sql)
            current = snapshot(project(sql))
            request = current.request
            ticket = request["requestId"]
            frame = assess(lambda: current, lambda _: "SHOW 1")
            expected = (HERE.parents[1] / "android/data/src/test/resources/coach-db-v1.json").read_text().strip()
            self.assertEqual(expected, frame)
            inbox = HERE.parents[1] / "android/data/src/test/resources/coach-inbox-v1.json"
            waiting, delivered, withdrawn = json.loads(inbox.read_text())

            # All SQL values below are fixed synthetic fixtures, never user or adapter text.
            create = (f"insert into coach_requests(request_id,body) values "
                      f"('{ticket}','{json.dumps(request)}')")
            deliver = f"insert into coach_results(request_id,frame) values ('{ticket}','{frame}')"
            withdraw = f"insert into coach_withdrawals(request_id) values ('{ticket}')"
            fetch = f"select row_to_json(i) from coach_inbox i where request_id='{ticket}';"

            def denied(statement, owner):
                sql(f"""do $$ begin
                    {statement};
                    raise exception 'unexpected permission';
                  exception when insufficient_privilege then null;
                  end $$;""", owner)

            sql(create, A)
            pending = json.loads(sql(fetch, A))
            self.assertEqual(waiting, pending)
            self.assertEqual(request, pending["body"])
            self.assertIsNone(pending["frame"])
            self.assertFalse(pending["withdrawn"])
            denied(create.replace(A, B), B)  # other owner's workout
            denied(deliver, B)
            denied(withdraw, B)
            denied(deliver.replace(request["revision"], "0" * 64), A)
            for _ in range(2):
                sql(f"{deliver} on conflict do nothing;", A)
                self.assertEqual(expected, json.loads(sql(fetch, A))["frame"])
            # An inconsistent retry must not replace the first request or result.
            sql(create.replace('"expires": 200', '"expires": 201') + " on conflict do nothing;", A)
            sql(deliver.replace('"UP"', '"DOWN"') + " on conflict do nothing;", A)
            stored = json.loads(sql(fetch, A))
            self.assertEqual(delivered, stored)
            self.assertEqual(request, stored["body"])
            self.assertEqual(expected, stored["frame"])
            self.assertEqual("", sql(fetch, B))
            for table in ("coach_requests", "coach_results", "coach_withdrawals"):
                denied(f"delete from {table}", A)
                denied(f"update {table} set request_id=request_id", A)
                self.assertEqual("0", sql(f"select count(*) from {table};", B))
                self.assertEqual("f", sql(f"select has_table_privilege('anon','{table}','select,insert');"))
            sql(withdraw, A)
            self.assertEqual(withdrawn, json.loads(sql(fetch, A)))
            self.assertEqual("", sql(fetch, B))
            self.assertEqual("0", sql("select count(*) from coach_withdrawals;", B))
            # A second request is withdrawn while its result is in flight.
            next_id = ticket[:-1] + "2"
            sql(create.replace(ticket, next_id), A)
            sql(withdraw.replace(ticket, next_id), A)
            sql(deliver.replace(ticket, next_id), A)
            for key in (ticket, next_id):
                terminal = json.loads(sql(fetch.replace(ticket, key), A))
                self.assertTrue(terminal["withdrawn"])
                self.assertIsNone(terminal["frame"])
            # Failed mailbox writes must not affect the ordinary workout RPC.
            self.assertEqual("applied", push(sql, LATEST, 5, local=2, base=3)["status"])

    def test_upload_retry_isolation_and_edit_during_read(self):
        with database() as sql:
            seed(sql)
            self.assertEqual("replay", push(sql, LATEST, 6)["status"])
            self.assertEqual("conflict", push(sql, LATEST, 2, local=2, base=999)["status"])
            for table in ("workout_sessions", "session_exercises", "session_sets"):
                self.assertEqual("2", sql(f"select count(*) from {table};", A))
                self.assertEqual("0", sql(f"select count(*) from {table};", B))
            sql("insert into exercises(slug,name,default_unit) values ('example','Example','kg');", B)
            other = "10000000-0000-4000-a000-000000000003"
            with ThreadPoolExecutor(max_workers=2) as pool:
                retries = [pool.submit(push, sql, other, 3, owner=B) for _ in range(2)]
                self.assertCountEqual([r.result()["status"] for r in retries], ["applied", "replay"])
            self.assertEqual("1", sql("select count(*) from workout_sessions;", B))
            initial = snapshot(project(sql))
            self.assertEqual([PRIOR, LATEST], [row["id"] for row in initial.sessions])
            self.assertEqual("UP", json.loads(assess(lambda: initial, lambda _: "SHOW 1"))["focus"]["signal"])

            def edit():
                sql(f"update session_sets set reps=2 where session_id='{LATEST}';", A)

            self.assertIsNone(project(sql, between=edit))
            changed = snapshot(project(sql))
            self.assertNotEqual(initial.request["revision"], changed.request["revision"])
            reads = iter([initial, changed])
            self.assertIsNone(assess(lambda: next(reads), lambda _: "SHOW 1"))
            self.assertEqual("DOWN", json.loads(assess(lambda: changed, lambda _: "SHOW 1"))["focus"]["signal"])
            self.assertEqual("conflict", push(sql, LATEST, 6)["status"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
