# 075 — Local authenticated mailbox transport

Status: done · Start: `843ce92` · [051](051-portable-coach.md) M4 · [ADR 011](../decisions/011-coach-delivery.md)

Owner approved an isolated local Auth and API test with synthetic accounts. No linked project, retained data, provider, app wiring, public port or deployment.

Outcome: sign in disposable users, push synthetic workouts, fetch a validated mailbox response over HTTP, verify owner isolation, retry after an API outage, withdraw, and verify logging is independent. Keep secrets ephemeral and out of command lines, output and files. Remove services after tests.

Plan: share disposable PostgreSQL setup, run pinned Supabase Auth and PostgREST in its private network namespace, exercise the API with real session tokens, then rerun the isolated database, replay and Android checks. Auth supplies its own `auth.uid()` and user tables; the original SQL-only replay keeps the shim. The HTTP replay starts with a network containing loopback only. Passwords and signing keys are generated per run. Services get configuration through stdin, not command arguments. No persistent volumes or host listeners.

Verified: `python3 -B scripts/coach-eval/transport.py` passed. Two distinct authenticated sessions, anonymous denial, cross-owner read and write denial, current revision, immutable mailbox rows, refused connection while API was stopped, token renewal, restored response after restart, upload replay, withdrawal, correction after a failed result write, logout and rejected renewal. `python3 -B scripts/coach-eval/database.py` passed both cases, `python3 -B -m unittest discover -s scripts/coach-eval` passed 38 and `scripts/check --offline` passed. `podman ps -a` showed no remaining containers. Images cached.

Review: pinned test-only Auth and PostgREST images, namespace entry via rootless Podman and `nsenter`, local trust on disposable database loopback, role grants, auth and workout revision checks. No assertion that logout immediately invalidates an issued access token. No gateway, TLS, Android HTTP client, provider or live account tested. Handoff: use the same isolated stack for a synthetic Android receiver exercise only; do not wire production.
