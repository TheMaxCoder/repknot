# 097 — Push after Finish: free Done and show real failures

Status: ready · starting commit: record when started (latest local `main`)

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

## Handoff
Not started. Phone builds are on hold, so the owner does not meet this before it is fixed.
