# 071 — Isolated database replay for sync and coaching

Status: in progress · starting commit `22446aa8a3ce6f4e5a8d85002e03931cd489f714`

## Outcome and scope

[051](051-portable-coach.md), [056 checklist](056-coach-delivery.md#integration-checklist-before-a-live-pilot), [ADR 011](../decisions/011-coach-delivery.md), [ADR 012](../decisions/012-health-workspace.md). Owner authorized local Podman with synthetic accounts. No linked project, real authentication, Health refresh, publish, real provider or deployment. No host DB port or persistent database volume.

## Plan and progress

1. Boot disposable rootless PostgreSQL 17, bootstrap only test auth roles and subject lookup, apply repository migrations, exercise real workout pushes, retry/conflict, owner isolation, scoped nested reads and revision changes through 068/070.
2. Test an isolated-only mailbox prototype: immutable requests and results, owner policies, duplicate handling, revocation and stale evidence. Keep SQL out of production migrations. Verify cleanup and project checks.

## Decisions, verification and handoff

PostgreSQL major matches the project config. Use an explicitly pinned image and only container-local SQL. The auth shim supplies synthetic claims; it cannot validate tokens or transport. `python3 -B scripts/coach-eval/database.py` passed the source test against the repository migrations. The initial mount options were unsupported; the standard image entrypoint now initializes the private memory-backed directory. Two simultaneous identical uploads resulted in one application and one replay. Separate owner rows stayed isolated. An edit to a nested set changed the parent revision, rejected the in-flight read and stale job, and changed the next assessment. `scripts/check` and 38 replay tests passed. No matching container remained after cleanup. Review: auth roles, session authorization, revision comparisons and disposal are confined to the test instance. Next test the mailbox prototype.
