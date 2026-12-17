# 095 — Finish means finish

Status: blocked · starting commit `7066e74` · 2026-12-18

## Outcome

Owner request (2026-12-18): finishing a workout ends it. After confirming Finish the
workout is locked for logging and uploads by itself; the finished screen loses Share,
Copy, Upload, Resume and Discard and keeps one Done. Separately, the exercise list
toggle shows the exercises still to do.

This supersedes [task 028](028-explicit-upload.md)'s explicit Upload tap, which was meant
for the period while the owner was testing on the phone. Automatic retry on app open and
network return (ADR 001) is unchanged.

## Acceptance

1. Confirming **Finish** in the existing dialog calls the new
   `SessionDao.finishAndRequestUpload(id, now())` (lead commit `06211ed`: one write sets
   finished and upload requested), then starts the push the way `upload()` does today
   (same `uploading` guard, `sync.refreshAndPush()` when it returned > 0). Offline, it
   stays requested and the existing retries push it later. Do not call `finishAt` and
   `requestUpload` separately.
2. A finished, pushed or conflicted session shows no set input: no "Next set" heading,
   load/reps/RIR fields or Log set/Update set button, and no per-set Edit or Delete. Sets
   still display. Exercise notes stay readable. There is no in-app correction after
   Finish (lead decision 2026-12-18: same as an uploaded workout today; the owner can
   explain a slip in a note). Do not change the editor.
3. Upload status moves to the top, directly under the title row: while pushing, the
   existing `UploadProgress` (steps and bar); when requested but not yet acknowledged,
   "Saved on phone · uploads when online" with a **Retry** text button; when pushed,
   "Uploaded". Conflict states keep their current text and Keep mine / Take theirs
   buttons, also at the top.
4. The bottom of a finished screen shows only a full-width **Done** when the upload is
   requested or the session is pushed (`done()` rules unchanged). A legacy finished
   session without an upload request (finished before this change) instead shows at the
   top "Saved on this phone · not uploaded" with an **Upload** button (existing
   `upload()`), and Done appears once it is requested. Conflict sessions keep their
   current behavior: no Done until resolved. Share, Copy,
   Upload, Resume workout and Discard are gone from this screen. History's Copy workout
   stays.
5. The exercise list toggle reads **Show remaining exercises** / **Hide remaining
   exercises** and lists only exercises whose logged sets are below their planned sets
   (exercises without a planned count count as remaining until they have one set). When
   none remain it shows "All exercises done". Edit workout stays below the list while in
   progress. Previous/Next still move through every exercise.
6. In-progress behavior is otherwise unchanged (Discard workout in the ⋯ menu still works).

## Scope

- `android/app/src/main/java/com/repknot/app/ui/WorkoutScreen.kt` (`SessionScreen`,
  `ExerciseCard` set input around line 497, `FinishSection`, `ButtonPair`, `UploadProgress`)
- `android/app/src/main/java/com/repknot/app/WorkoutViewModel.kt` (`finish`, `upload`,
  `done`, `resume`; remove `share` only if nothing else uses it)
- `android/app/src/main/res/values/strings.xml` (new and renamed strings; delete unused ones)
- JVM tests next to existing ones for the remaining-exercises filter and the finish →
  upload request.
- `e2e/workout-review.yaml`: rewrite for the new finish (Finish → review visible, no Log
  set, Uploaded or the pending line, Done returns Home). It now uploads to the synthetic
  test account; do not add a discard after finish.

## Out of scope (do not modify)

`android/data/**` (DAO, Room, sync), `supabase/**`, `docs/**` including
`docs/features.json`, other e2e flows, HistoryScreen, check-in upload behavior.
If acceptance needs a DAO change, stop and report.

## Verification (worker)

- `scripts/check` passes.
- New JVM tests pass.

## Verification (lead)

- Diff review, especially the finish → upload request ordering and that nothing pushes an
  in-progress workout.
- `scripts/e2e` all flows on the emulator; manual check of the finished screen online and
  offline (airplane mode) on the synthetic account.
- Features: lead adds entries for automatic upload on finish, locked logging after
  finish and the remaining-exercises list.

## Progress

Inspected the finish/upload path and the existing workout editor after the lead's atomic
DAO change. No implementation changes made. Existing unrelated working-tree changes were
left untouched. Blocked on the correction path in acceptance 2.

## Decisions and discoveries

`SessionDao.finishAt` and `SessionDao.requestUpload` are separate database writes. A
process death or error between them can leave a finished session without upload intent;
existing retries do not pick it up. The lead resolved this with the atomic DAO write in
`06211ed`. The finish/upload ordering and intent remain sync logic requiring careful review.

Acceptance 2 says corrections go through ⋯ → Edit workout, unchanged, but the menu and
editor are only available for in-progress sessions. The editor changes the exercise list;
it has no set correction UI, and its structural DAO operations reject finished sessions.
Hiding per-set actions would remove the existing finished-session set correction path.

## Worker verification results

- `scripts/review-due`: reported four commits ahead of origin/main containing code not
  yet change-reviewed.
- `scripts/check`: passed on the existing baseline, before implementation (rerun after
  inspecting the updated task; build, lint and existing JVM tests passed).
- Current session `scripts/review-due`: reported seven commits ahead of origin/main
  containing code not yet change-reviewed.
- New JVM tests: not written or run; implementation blocked before changes.
- Device checks: not run; no app changes made. Lead verification remains pending.

## Handoff

Question: Must finishing and marking upload requested be atomic against process death
and write failures? If yes, please authorize a narrowly scoped `android/data/**` DAO
change and its appropriate Room tests. If no, explicitly accept the possibility of a
finished workout stranded without upload intent after an interruption between writes.

Lead answer (2026-12-18): yes, atomic. The lead added and device-tested
`finishAndRequestUpload` in `06211ed`; `android/data/**` stays out of the worker's scope.

New question: Acceptance 2 says post-finish corrections go through ⋯ → Edit workout
unchanged, but that editor is inaccessible after finishing, cannot edit sets, and its DAO
operations reject finished sessions. Should this task instead intentionally leave finished
workouts without a correction path, or should a correction path be specified and its scope
(including any data changes) authorized? Until answered, no implementation has been made.

Also, existing finished sessions can have `uploadRequested = false`, and conflict sessions
cannot be closed by the current `done()`; acceptance 4 says Done is always enabled once
finished and `done()` can close it. Should these legacy unrequested and conflict states be
closable with Done, and should legacy unrequested workouts be requested automatically?

Next action: lead resolves these questions, then worker implements acceptance 1–6 with
atomic `finishAndRequestUpload` and runs the specified checks.
