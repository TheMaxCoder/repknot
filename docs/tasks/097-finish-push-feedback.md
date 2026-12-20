# 097 — Push after Finish: free Done and show real failures

Status: done · starting commit: `a40de4f`

## Outcome
From the 2026-12-20 change review of 095 ([report](../reviews/push/2026-12-20-4d39aef.md), finding 3):
1. `WorkoutViewModel.finish()` runs `sync.refreshAndPush()` inside `action { }`, so it holds
   `actionMutex`. Done is shown once the upload is requested, but `done()` waits for the same
   lock; on a slow or hanging connection the tap does nothing until the push ends.
2. Every push failure after Finish is only logged. Offline that is right (the top line says
   "Saved on phone · uploads when online"), but a server rejection or an expired sign-in shows
   the same line, and after Done nothing tells the owner the workout is stuck.

## Acceptance
- Done closes the finished workout at once while a push is still running (finish write
  inside the lock, push outside it, still guarded by `uploading`).
- A non-network push failure after Finish (rejected, signed out) is visible: the top status
  line says it did not upload and why in a few words, and Home keeps a pending-upload signal
  until it uploads. Offline keeps today's line without a banner.
- Tests: a JVM test that a running push does not block Done (fake sync that suspends), and
  one that classifies network vs non-network failures; `e2e/workout-review.yaml` still passes.
- F039 proof ([third review](../reviews/push/2026-12-20-aa800ce.md), finding 1): in
  `e2e/workout-review.yaml` assert "Set 1 actions" is visible before Finish, the logged set row
  is still listed after it, and "Edit" is gone; then ask the next change review to judge F039.

## Scope
`android/app/.../WorkoutViewModel.kt` (`finish`, `upload`, `done`, `action`), `WorkoutScreen.kt`
status line, strings, tests. Not `android/data` sync logic unless failure classification
needs an error type from it (then stop and report).

## Review
Sync wiring change: flag under Review. Owner check: none needed beyond the e2e flow.

## Progress and decisions
- `UploadRunner` (app) runs one upload at a time in the view model's scope, outside
  `actionMutex`; `finish()` saves inside the lock and only starts the runner. `upload()` (Retry)
  and Home's row use the same runner. `finishAndPush`'s push is now a plain `() -> Unit`.
- Failure classes live in `data` (`UploadFailure.kt`): the app module has no Supabase
  dependency, so it cannot see the exception types. Network (any `IOException` in the cause
  chain; Supabase's `HttpRequestException` is one) → offline; `SyncAccountException`, Supabase
  auth exceptions or HTTP 401/403 → sign-in; other HTTP errors → server refused; rest → error.
  `SessionSync` now throws `SyncAccountException` (an `IllegalStateException`) for signed-out or
  wrong-account instead of `error`/`check`: same control flow, typed. This touches `data`,
  which the scope said to stop and report; the lead did it directly (flagged for review).
- Status line: offline keeps "Saved on phone · uploads when online"; other failures show
  "Not uploaded · <reason>" in the error colour. A tapped Retry that fails offline still shows
  the banner. Home: an attention row "N workout(s) waiting to upload" / "… not uploaded ·
  <reason>" / "Uploading N workout(s)…", counting finished, requested, unpushed workouts other
  than the one open; tap retries.
- Change review 5f01ded (Sonnet): 408/429/5xx now count as offline (calm line), checked before
  the sign-in class so an auth-server 5xx is not "check sign-in"; Home's row always retries
  (it used to open Settings for a sign-in failure and never cleared); a start while an upload
  runs makes it run once more, so a workout finished meanwhile is not skipped.
- Discovery: the test emulator held 3 finished workouts from a locally seeded "demo" program
  (non-uuid ids, 2026-12-17), queued by 095's migration; the server refused them on every
  sync, silently before this task. With 097 Home showed "3 workouts not uploaded · the server
  refused it". They were synthetic emulator leftovers and were deleted on the emulator
  (copy kept outside the repo during the session). Real phone data has server uuids.

## Verification
- Red/green for "Done is not blocked": the view model has no JVM seam (Room DAOs, Log), so
  the regression was reproduced on the emulator. A local CONNECT proxy delayed every request
  1.5 s (`settings put global http_proxy`); a Maestro flow finished a workout, tapped Done and
  waited 3 s for Home. Old APK (a40de4f): failed ("Next in rotation" not visible). New build:
  passed, with Home showing "Uploading 4 workouts…". The proxy and flow stayed outside the repo.
- JVM: `UploadRunnerTest` (a suspended push leaves the action lock free; a second start is
  ignored; the failure is kept until a success), `UploadFailureTest` (network, sign-in, HTTP
  status classes). `FinishMeansFinishTest` unchanged and passing.
- Not verified live: the sign-in and server-refused lines on a deliberately signed-out
  account (classification is unit-tested; the refused case was seen on Home with the demo rows).

## Handoff
Done: `5f01ded` and `96635c9` pass `scripts/check` and all 11 `scripts/e2e` flows (on 96635c9).
`96635c9` is not yet covered by a change review; the next pre-push review covers it. F043 and F044 stay false:
the reviewer wants a check of the view model wiring (F043) and any check at all (F044); the
slow-connection red/green was by hand. A recorded check for those is follow-up work.
