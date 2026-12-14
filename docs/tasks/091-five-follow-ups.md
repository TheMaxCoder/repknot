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

`scripts/review-due` clean at the reviewed branch tip. `d3b6723` reproduced both a missing second page and replacement of a good cached workout. The unchanged two `HistoryDownloadTest` cases passed after ordered paging, exact totals, comparing multi-page reads and checking embedded counts before adoption. `scripts/check --offline` passed. An isolated PostgREST probe against the Android projection with a one-row cap returned one child but the correct larger count for both relations. Oversized nested collections fail closed, not silently truncated. Check-ins use the same exact page reader. No hosted access. `c3112bc` fixes the history issue. [048](048-check-in-delete-intent.md) passed both regression cases, upgrade and cancellation. Schema 12 adds a queue of IDs, with no retained measurement data. Three opt-in integrations skipped. Next: isolated scheduled check and publication tests. Work on the earlier checkout stays separate. Record sync, migration, auth, concurrency and skipped checks explicitly.
