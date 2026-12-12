# 056 — Read-only coach delivery

Status: done · starting commit `05ef9588e5a26712119e901ae51641d352dde055` · 2026-12-12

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

Snapshot step, baseline `c6e1818`. Map the existing transactional archive into
local weekly facts, preserving incomplete/conflicted rows and timing. Require
a current, fully synchronized window for remote observations. Test revision
changes, pending edits, chronology and agreement with a laptop digest.

Snapshot implemented. The Python fixture and Kotlin projection now bind
the same training day and sorted session IDs and server revisions via SHA-256.
The digest detects changes under normal server revision semantics. It provides
no authentication. A day change invalidates v1 even before the maximum TTL.
Assume whole elapsed minutes, ignore drafts and exclude malformed unit rows
at session granularity. Use synced results only with matching device owner,
enabled coaching and a fully acknowledged window. No automatic upload.
The snapshot checks cover local completions, time gaps, edits, drafts,
conflicts, malformed units, expiry by date and the shared message.

### Integration checklist before a live pilot

- [066](066-laptop-evidence.md) reproduced v1 evidence on synthetic sessions.
  Per [ADR 012](../decisions/012-health-workspace.md), derive scoped revision
  evidence inside the existing Health refresh before compaction, not via a
  second reader. Complete and consistent live input remains unverified.
- Add an owner-scoped mailbox, immutable request IDs and authenticated withdrawal
  markers. Verify policies, grants, duplicate delivery and cross-owner denial
  with isolated synthetic accounts. Never assume the canonical project is scratch.
- Atomically persist receiver state and serialize transitions. Recheck the
  signed-in owner after awaits, reconcile on edits, disable and sign-out, and
  schedule expiry even without refresh. Verify actual reconnect and restart.
- Keep the upload path independent of optional coaching errors. Check the stock
  logging flow with coaching disabled on the synthetic device. No approval verb.

Final synthetic checks: `scripts/check` passed including eight delivery and
five snapshot cases. `python3 -B -m unittest discover -s scripts/coach-eval`
passed 19 tests. No schema, DAO, UI or device changes. Live integration above
remains untested. No outstanding edits for this slice. Next [051 M5](051-portable-coach.md)
can display local feedback independently.
