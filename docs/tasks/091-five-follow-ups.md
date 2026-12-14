# 091 — Close the five remaining review findings

Status: in progress. Start `218970e` on top of [090](090-release-cleanup.md). Isolated work only. No publication, live access, phone, real history or new dependencies.

## Plan and acceptance

1. Reproduce the unpaged `SessionSync` read under a cap. Require stable ordering and exact totals, including children; reject missing, overlapping or inconsistent results before `SessionDao.replaceCache`. Keep draft and conflict semantics. Verify an actual complete snapshot still removes obsolete cache entries. Cover check-ins where the same pattern applies.
2. Complete [048](048-check-in-delete-intent.md), starting at schema 11. Retry only under the bound account. Test stale fetches, durability, upgrade and cancellation.
3. Independently inspect the automatic and manual publication paths using only isolated code and synthetic fixtures. Prevent late automatic publication hiding a newer manual brief. No live writes or timer changes.
4. Exercise reversed correction commits against the scheduled check under ADR 016. Detect a changed session even if the maximum timestamp did not move. No private source or data in this repository.
5. Done independently first: storage and account decisions moved out of composition. Both flows passed; see [092](092-ui-storage.md).
6. Run the combined checks, fresh installed flows and independent review. Triage findings. Report any remaining risks; no merge or push.

## Verification and handoff

`scripts/review-due` clean at the reviewed branch tip. Next: exercise short reads against the actual history decoder. Work on the earlier checkout stays separate. Record sync, migration, auth, concurrency and skipped checks explicitly.
