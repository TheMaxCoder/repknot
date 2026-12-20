# 100 — Prove Home's waiting-to-upload row and give a refused workout a way out

Status: in progress · starting commit `9f4a36f` · 2026-12-20

From finding 2 of the 2026-12-20 change review and
097's open evidence (F043, F044).

## Outcome

- The count behind Home's "waiting to upload" row is a pure function with a JVM test
  (finished, upload requested, local revision ahead of pushed, not the open session), and
  F044 gets that test as its check.
- F043 gets a check that fails if the push after Finish moves back inside the action lock
  (drive `WorkoutViewModel.finish()`/`done()`, not only `finishAndPush`).
- A workout the server refuses on every attempt (a 4xx other than auth, timeout or rate
  limit) has a way out of the row. Decide with the owner before building: show it as a
  conflict to resolve, or let the owner discard the local copy. Finished workouts are
  read-only since 095, so today the row never leaves.

## Plan

1. Extract the predicate, test it, set F044's check (new feature entry if wording changes).
2. View-model test for F043.
3. Ask the owner about the refused-workout exit; implement with an e2e flow if UI changes.

## Progress

- Owner decision 2026-12-20: option B, discard the phone's copy
  ([sync decisions](../decisions/sync-and-data.md) 4).
- Step 1 done: `waitingToUpload` / `pendingUploads` in `UploadRunner.kt`, tested by
  `PendingUploadsTest`; F044's check is now that class.
- Step 3 done: `SessionSync.refused` (in memory; `refusedAfter` tested by `RefusedUploadsTest`),
  `SessionDao.discardUnuploaded` (guarded: finished with unacknowledged changes; emulator test
  `SessionStoreTest.aRefusedWorkoutCanBeDiscardedOnlyWhileItsChangesAreUnuploaded`). Home's row
  opens a refused workout; its history screen explains and offers Discard phone copy with a
  warning naming the sets lost. New entry F046.
- No Maestro flow for step 3: a refusal needs the local data changed behind the app (sqlite on
  the emulator), which Maestro cannot do. Checked by hand on the emulator as test2: pointed a
  logged exercise at an unknown exercise id, finished, saw "the server refused it" on the
  status line and Home's row, tapped through, discarded; row gone, row/exercises/sets deleted.
- Step 2 (F043 view-model test) not done: `WorkoutViewModel` has no JVM test harness (Room DAO,
  `SessionSync` with a live client). It needs fakes for both; worth its own small task.

- Change review `docs/reviews/push/2026-12-20-c0b80dd.md` (Sonnet) left three findings here:
  - Finding 2: `WorkoutViewModel.discardRefused` runs inside `action`, so it holds `actionMutex`
    while `SessionSync.discardRefused` waits on the sync mutex; a hanging push then stalls every
    action. Fix: run it outside `action` with its own guard, as the upload runner does.
  - Finding 3: every non-auth 4xx counts as refused, including endpoint errors (404 during a
    deploy, client/server mismatch); then Home's row stops retrying and the page says "Retrying
    won't help". Options: keep a retry on the refused page, retry first and open on a second
    refusal, or narrow refused to data statuses (400/409/422 with a PostgREST body). The owner
    picks; the reviewer's first option is the smallest.
  - Finding 4: F044's check covers the count, not "says why"; F046's covers only `refusedAfter`.
    Point F046 at a JVM check of the discard path and the sets-lost count, or leave it false.

## Handoff

Next action: fix review finding 2 (lock) and ask the owner about finding 3; then F043's
view-model check (step 2) and better checks for F044/F046 (finding 4); then mark done.
