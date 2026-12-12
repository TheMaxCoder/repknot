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
create role anon nologin;
create role authenticated nologin;
create schema auth;
create table auth.users(id uuid primary key);
insert into auth.users values ('{A}'), ('{B}');
create function auth.uid() returns uuid language sql stable as $$
  select (current_setting('request.jwt.claims', true)::jsonb ->> 'sub')::uuid
$$;
grant usage on schema auth to anon, authenticated;
"""


def podman(*args, data=None, timeout=30):
    return subprocess.run(["podman", *args], input=data, stdout=subprocess.PIPE, text=True,
                          check=True, timeout=timeout).stdout.strip()


@contextmanager
def database():
    if podman("info", "--format", "{{.Host.Security.Rootless}}") != "true":
        raise RuntimeError("Use rootless Podman")
    # Trust only the private Unix socket. No network, no persistent volume. Bound orphan lifetime.
    container = podman("run", "--rm", "-d", "--timeout=180", "--pull=missing", "--network=none",
                       "--image-volume=ignore", "--tmpfs=/var/lib/postgresql/data:rw,size=256m",
                       "-e", "POSTGRES_HOST_AUTH_METHOD=trust", IMAGE,
                       "postgres", "-c", "listen_addresses=", timeout=150)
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

        sql(BOOTSTRAP)
        for path in sorted(MIGRATIONS.glob("*.sql")):
            sql(path.read_text())
        yield sql
    finally:
        podman("rm", "--force", "--ignore", container)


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
    sql("insert into exercises(slug,name,default_unit) values ('example','Example','kg');", A)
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
