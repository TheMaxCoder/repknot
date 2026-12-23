# 102 — Recover workouts when an upload conflicts or loses its reply

Status: done · starting commit `90146a1` · 2026-12-24

## Outcome and scope

After Finish and Done, Home or History gives the owner a way to resolve any conflict for that workout, including after restart. If the server saved the first upload and its reply was lost, retry acknowledges the existing copy when the saved server revision still matches. A real competing edit or deletion still requires a choice. Preserve offline Finish, Done during upload, and the legacy share and upload paths.

## Plan and progress

Do step 1 for both halves first, as test-only commits that fail for the expected reason.

1. **Regressions.** In `:data` device tests with a synthetic snapshot: a finished workout with
   upload requested, no base revision and never shared must still be pending after a history
   refresh that contains it. In `SharedSessionIntegrationTest`: a push whose reply is lost is
   acknowledged by the next sync, and the same case with a server edit in between ends in
   conflict with the phone's sets intact. In the app's unit tests: a conflicted workout that is
   not open in the logger is reported to Home.
2. **Lost reply (finding 2).** In `SessionDao.replaceCache`, leave a `finished` row with
   `uploadRequested` alone; `push_session` then answers replay or conflict. Rows without an
   upload request (the legacy share path) and rows already in conflict keep today's handling.
   No server change.
3. **A way to choose (finding 1).** Follow the refused-workout pattern from task 100:
   - Home gets its own attention row for workouts in `conflict` or `conflict_deleted` that are not
     open in the logger, separate from the waiting-to-upload row. It opens the workout in History.
   - The History workout screen shows the same text and Keep mine / Take theirs buttons as the
     logger, from one shared composable. If the choice removes the workout, go back.
   - `keepMine` and `takeTheirs` take a workout ID, in the view model too, and do nothing unless
     that row is still in conflict (double tap, or a sync that settled it first). The logger
     passes its own ID.
   - Keep mine saves the choice in Room and starts the upload through the upload runner. It must
     not hold the view model's action lock during the network call: an older workout may be
     resolved while another is being logged.
4. Update [sync and data §3–4](../decisions/sync-and-data.md) and architecture notes with the code.

Accepted limit: if the reply was lost and the session notes were then edited, the server sees a
newer phone revision without a base and reports a conflict. The owner can now resolve it.

## Discoveries and verification

Findings 1–2 of the [weekly review](../reviews/2026-12-24.md) were confirmed by reading `SessionSync`, `SessionStore`, `WorkoutViewModel` and `AppNavigation`, then reproduced by the regressions.

Built on branch `102-upload-recovery` (2026-12-24); plan steps 1–4 done.

- Regressions `2954015`, red on unfixed code: `PendingUploadsTest.aConflictedWorkoutThatIsNotOpenIsReported`, and in `UploadRecoveryTest` the pending-after-refresh and lost-reply cases. Fix `9597b76`.
- The integration test skips without the synthetic account, so `FakeBackend` (in the `:data` device tests) stands in for sign-in, history and `push_session`, keeping its replay and conflict order.
- `SessionSync.keepMine` and `takeTheirs` now only write the choice (one Room transaction, no sync lock) and report whether it applied. Keep mine also marks the workout for upload, so a never-requested legacy conflict uploads too.
- Second accepted limit: if the reply was lost and the server copy was then deleted, the retry uploads it again, because the phone has no base revision that would tell. The same happened before this change.
- No existing e2e flow can create a conflict: it needs a second writer on the server, which a flow cannot drive. Checked by hand on the emulator with synthetic rows seeded into the app's database: Home row, History and logger controls for both kinds, Keep mine and Take theirs, and a second workout in progress.

Verified: unit tests, `:data:connectedDebugAndroidTest`, and the history-opens-workout, logged-set-survives-kill, start-and-discard-workout, workout-review, current-rest and remaining-exercises flows.

## Handoff

Merged as `4139513`. `scripts/test-sync-integration` fails on `2954015` with the false conflict and
passes on the merge; `scripts/check`, the `:data` device tests and the full e2e suite (12 of 12 on
`3b7b8b4`) pass; the [change review](../reviews/push/2026-12-24-3b7b8b4.md) found nothing. Countable
proof for F049 and F050 is left in [task 100](100-upload-row-proof.md).
