# 056 — Read-only coach delivery

Status: in progress · starting commit `05ef9588e5a26712119e901ae51641d352dde055` · 2026-12-12

## Outcome and scope

[051 M4](051-portable-coach.md). Decide how to receive prepared results with
the laptop asleep. Prove a read-only contract under retries, stale evidence,
disconnect and account changes. No live publication, UI, credentials or
changes to training records.

## Plan and progress

1. Trace authenticated publication, cache and sign-out. Record the trust boundary.
2. Implement a versioned contract and deterministic receiver with synthetic tests.
3. Exercise revocation, undo, fallback and partial failure. Record integration gaps.

## Decisions, verification and handoff

Reviewed ADRs 003, 005, 006 and 010. `scripts/check` passed, including six receiver tests.
`python3 -B -m unittest discover -s scripts/coach-eval` passed all 18 tests.
No runtime or schema changes. Device and live sync untested.

[ADR 011](../decisions/011-coach-delivery.md) records the path and account
boundary. Steps 1–2 implemented. V1 allows one locally verifiable finding,
zero plan changes, no approval messages. Undo means dismissal. Assumptions
for replay are a maximum seven-day lifetime and 8192 character compact
frames. The trusted caller supplies an immutable request, full snapshot
revision and current access on every transition. The receiver is pure and
requires serialized updates and durable storage from its eventual caller.
The first six JVM tests cover disconnect, cache restoration, terminal states,
stale access, malformed input and references. Next verify a shared frame
against a synthetic laptop job and exercise fallback to ordinary logging.

Step 3 replay after `cb1de9e`. The shared synthetic JSON lines pin proposal and
receipt bytes. A Python job survives restart and disappears on correction.
The Android test replays loss before commit, retries and verifies ordinary
rotation and prefill after disable. These are independent fixture checks,
not a network transfer or device persistence test. `scripts/check` passed
including eight receiver tests. `python3 -B -m unittest discover -s scripts/coach-eval`
passed 19 tests. Next derive a reproducible snapshot revision and local
review from `SessionDao.allSnapshots()` values. No unrelated work staged.
