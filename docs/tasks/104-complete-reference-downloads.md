# 104 — Keep the program cache when a download is incomplete

Status: in progress · starting commit `90146a1` · 2026-12-24

## Outcome and scope

Refresh replaces exercises and programs only after the phone has received the complete snapshot, including program workouts and prescriptions. An interrupted or capped read keeps the last good cache and its active program. Follow [sync and data §2](../decisions/sync-and-data.md).

## Plan and progress

1. **Regression first.** Seed the cache, then feed a capped response through the same code the
   sync uses: once with missing top-level rows, once with missing workouts inside a program,
   once with missing prescriptions inside a workout. The old cache and active program must
   survive. A complete refresh must still add and remove rows. If the fetch needs a seam for
   the test (page functions passed in, as `refreshHistory` does), add only that in the test commit.
2. **Fix.** Read exercises and programs through `page` and `completeRows` in `HistoryDownload.kt`,
   and ask the server for child counts the way `SESSION_COLUMNS` does. Check them with the same
   child check history uses. Make its error wording and file name neutral if it now serves both.
   Replace the cache in the existing transaction, only after both reads pass.
3. An account with no programs or exercises is valid: a counted zero is complete.
4. Run one sync against the synthetic account to prove the count columns are accepted by the
   real server, not only by the fixture. Update sync and data §2 only if its wording is off.

## Discovery, verification and handoff

Finding 4 of the [weekly review](../reviews/2026-12-24.md) was confirmed by reading `ReferenceSync`, `ReferenceStore` and the configured row cap. The unpaged reads predate the reviewed range. No hosted failure or cache loss was observed. Start with the capped-response fixture, then run `scripts/check` and the relevant Room checks.
