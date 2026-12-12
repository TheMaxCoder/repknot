# 066 — Reproduce weekly delivery evidence on the laptop

Status: done · starting commit `9405dba20dd6ebf439e68297e17d9c71bb970f5f`

## Outcome and scope

[051](051-portable-coach.md), [056 checklist](056-coach-delivery.md#integration-checklist-before-a-live-pilot), [ADR 011](../decisions/011-coach-delivery.md). Prove the v1 finding and window digest independently from synthetic uploaded sessions. No live read, mailbox, device behavior, export changes or model access.

## Plan and progress

1. Share invented server-shaped sessions. Prove Android maps them to the existing wire frame and additional findings through the real snapshot and receiver.
2. Derive eligible focuses in Python from an owner-scoped snapshot, replacing the hard-coded job finding. Reject invalid or mismatched revisions. Exercise chronology, scope and comparison boundaries.

## Decisions, verification and handoff

The v1 payload carries only exercise, unit, signal and ordered session IDs. No need to reproduce local-only minutes or warning strings. Bind every in-window revision, even if its workout contributes no finding. The digest is neither authentication nor proof of row contents. `scripts/check` passed all seven CoachSnapshotTest cases. Android resolved the existing UP frame, timed DOWN and effort-adjusted HOLD from the shared unordered fixture. Android checkpoint `f4f09ec`.

The independent Python replay builds the same proposal bytes, now deriving the digest and selected finding from the fixture rather than supplying the answer. The job persists across reopen and a correction invalidates it. Covered missing, duplicate, changed and stale revisions, window boundaries, same-day chronology, effort, top sets, gaps and flat runs. `python3 -B -m unittest discover -s scripts/coach-eval` passed 28 tests; `scripts/check` passed. No emulator needed for replay and JVM test changes.

Review: the digest assumes server revision semantics. The two implementations need joint regression coverage when comparisons change. No authentication, live source, policy tests, mailbox or transport verified. Next build the isolated scoped snapshot source in [051](051-portable-coach.md); owner binding and completeness are caller obligations, not properties of a list of sessions.
