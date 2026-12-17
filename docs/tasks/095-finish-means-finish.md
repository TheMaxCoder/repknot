# 095 — Finish means finish

Status: done (online upload after Finish not yet seen on a signed-in device) · starting commit `7066e74` · 2026-12-18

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

Implemented acceptance 1–6 in `418eebb`: atomic finish and push, locked completed
logging, upload status and Done, remaining exercise filter, JVM tests and updated review
flow. Worker verification passed. Lead review and full device verification remain.

## Decisions and discoveries

`SessionDao.finishAt` and `SessionDao.requestUpload` are separate database writes. A
process death or error between them can leave a finished session without upload intent;
existing retries do not pick it up. The lead resolved this with the atomic DAO write in
`06211ed`. The finish/upload ordering and intent remain sync logic requiring careful review.

The lead clarified that finished sessions have no set correction path, legacy unrequested
sessions retain an Upload action, and conflicts have no Done until resolved. Unplanned
exercises remain until one set; a planned count of zero is already complete.

Review: finish-to-upload ordering and retry behavior change sync logic. The JVM finish
test covers the ordering helper and conditional push, not a real DAO/sync integration;
lead should review the wiring and offline behavior.

## Worker verification results

- `scripts/review-due`: reported four commits ahead of origin/main containing code not
  yet change-reviewed.
- `scripts/check`: passed on the existing baseline, before implementation (rerun after
  inspecting the updated task; build, lint and existing JVM tests passed).
- Current session `scripts/review-due`: reported seven commits ahead of origin/main
  containing code not yet change-reviewed.
- `scripts/check`: passed after implementation, including both new `FinishMeansFinishTest` JVM tests.
- `scripts/e2e e2e/workout-review.yaml`: passed on the synthetic emulator with a dirty
  checkout, so not recorded as commit evidence. It uploads the synthetic workout.
- GPU rendering: host Mesa confirmed. `scripts/init --stop`: stopped emulator.
- `git diff --check`: passed. Full e2e and manual online/offline checks remain for lead.

## Lead review (2026-12-18)

- Bug fixed: the worker's `finish()` returned before saving when another upload held the
  `uploading` guard, losing the Finish tap. Now the finish always saves; only the push is
  skipped and left to the running upload or a later retry.
- A failed push after Finish no longer shows the red "Action failed" banner (offline it
  appeared for a queued workout); the top status line explains it.
- `e2e/common/start-at-home.yaml` closes a finished workout left open by an interrupted
  run, which otherwise blocked every later flow.
- Features F038–F040 added; architecture and ADR 001 note updated.
- Verified: `scripts/check` passed; `scripts/e2e` all 10 flows passed; manual offline
  check on the emulator: Finish shows "Saved on phone · uploads when online" with Retry at
  the top, no set input or set actions, one Done, no banner; Show remaining exercises
  lists only exercises with sets left.
- Not verified: the online upload itself. The emulator is signed out ("Sign in to sync",
  the configuration-recovery item in status), so Retry and the network-return retry could
  not push. Check on a signed-in device.

## Handoff

Done apart from the signed-in upload check above. Next: owner phone check once phone
builds resume.
