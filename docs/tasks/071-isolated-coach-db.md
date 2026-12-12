# 071 — Isolated database replay for sync and coaching

Status: done · starting commit `22446aa8a3ce6f4e5a8d85002e03931cd489f714`

## Outcome and scope

[051](051-portable-coach.md), [056 checklist](056-coach-delivery.md#integration-checklist-before-a-live-pilot), [ADR 011](../decisions/011-coach-delivery.md), [ADR 012](../decisions/012-health-workspace.md). Owner authorized local Podman with synthetic accounts. No linked project, real authentication, Health refresh, publish, real provider or deployment. No host DB port or persistent database volume.

## Plan and progress

1. Boot disposable rootless PostgreSQL 17, bootstrap only test auth roles and subject lookup, apply repository migrations, exercise real workout pushes, retry/conflict, owner isolation, scoped nested reads and revision changes through 068/070.
2. Test an isolated-only mailbox prototype: immutable requests and results, owner policies, duplicate handling, revocation and stale evidence. Keep SQL out of production migrations. Verify cleanup and project checks.

## Decisions, verification and handoff

PostgreSQL major matches the project config. Use an explicitly pinned image and only container-local SQL. The auth shim supplies synthetic claims; it cannot validate tokens or transport. `python3 -B scripts/coach-eval/database.py` passed the source test against the repository migrations. The initial mount options were unsupported; the standard image entrypoint now initializes the private memory-backed directory. Two simultaneous identical uploads resulted in one application and one replay. Separate owner rows stayed isolated. An edit to a nested set changed the parent revision, rejected the in-flight read and stale job, and changed the next assessment. `scripts/check` and 38 replay tests passed. No matching container remained after cleanup. Review: auth roles, session authorization, revision comparisons and disposal are confined to the test instance. Source checkpoint `6ae9539`.

The test-only `mailbox.sql` adds owner-scoped immutable requests, results and withdrawals. A security-invoker view masks withdrawn frames, including results arriving later. Android and PostgreSQL share a synthetic frame. `python3 -B scripts/coach-eval/database.py` passed both tests, including retries with changed content, cross-owner denial, anonymous grants, late withdrawal, and continued upload after rejected writes. `scripts/check` passed including eight CoachSnapshotTest cases. `python3 -B -m unittest discover -s scripts/coach-eval` passed 38. No matching containers remained; the image is cached. Health stayed clean.

Review: RLS, grants and session claims are simulation only. The mailbox does not distinguish two clients of one account. Content validation, expiry and stale-data checks remain receiver responsibilities. Do not deploy these test tables. No emulator: JVM receiver fixture and scripts only. No token, API, live refresh, network outage or phone-to-database run. Next: local receiver persistence and lifecycle replay per 056 before any transport integration.
