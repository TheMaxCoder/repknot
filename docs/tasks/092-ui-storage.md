# 092 — Separate local review and quick input from storage

Status: done. Start `218970e`. Fifth finding in 091. Worker implementation step only. Lead handles integration, device checks and final review.

## Scope and acceptance

Refactor `android/app` LocalWorkoutReview.kt and QuickInputDialog.kt. Preserve behavior, strings and appearance. No account checks, Room access or file operations in composables. Use small testable state owners outside ui/, following existing ViewModels and app wiring. Expose local-only operations behind APIs (small additions to data allowed; do not touch session sync, check-ins, schemas, migrations or auth implementation). No new dependencies.

- Observe Home comparison only while open and started. Clear prior values on close, stop or account change. Fail closed when signed out, missing binding or wrong owner. Keep invalidation tracking, cancellation, and errors. Preserve exactly the current binding policy; do not relax or change authorization.
- Preserve exercise-specific questions vs global ideas, local-only storage location, save/delete/reload, error/retry, voice and timer behavior. No stale list from a prior exercise, category or dialog. UI may own transient draft and voice state. Do not retain screen contexts in longer-lived objects.
- Add focused JVM tests for extracted decisions and persistence state (denial, successful reload, failure). No features file edits. No changes to other tasks, flow expectations or docs except this task. No network, emulator, other repos, deployment, outside worktrees, private-data or credential reads. Never display secrets. No subdelegation.

## Plan and verification

Read the existing paths and existing tests. Implement and run `scripts/check --offline`. Leave changes uncommitted for lead device review, including this task; this overrides the default worker commit instruction. Lead will inspect the diff, run `scripts/e2e` and check touched screens. Do not run git add or commit. If blocked, explain exactly why.

## Progress

- Extracted the local review observer and binding decision into an app-level owner. The dialog starts it only while started; cancellation clears the displayed state. Room invalidations and account changes still cancel prior reads.
- Extracted Quick input persistence state into a dialog-scoped owner keyed by question context and category. Disposal cancels pending UI updates; the existing store and no-backup location are unchanged. Draft, dictation and timer remain in the UI.
- Added JVM coverage for binding denial, denied reads, successful persistence reload and failed reload retaining the previous list.

## Decisions and discoveries

- The offline build normally reads the local environment file. The check ran in a network-isolated mount namespace with an empty file masking it, so no credentials were read. The resulting debug APK has no configured backend and must not be used as evidence for account-dependent device checks.

## Verification

- `scripts/review-due`: no output.
- `scripts/check --offline` in the masked, network-isolated namespace: passed (build, lint and JVM tests). An earlier run failed because the new asynchronous test asserted before its owner coroutine ran; yielding to the coroutine fixed the test. Two initial sandbox setup attempts failed before a build completed (unreadable device mask; then a mount hiding Git metadata).
- Lead: reviewed lifecycle, cancellation, file location and binding checks, collapsed the duplicate category enum. `scripts/check --offline` (configuration not verified; see [093](093-release-and-workflow.md)) and `scripts/e2e e2e/local-workout-review.yaml e2e/quick-input.yaml` passed. Inspected both dialogs on the synthetic offline emulator. Account-denied rendering only; authenticated comparison not exercised.

## Handoff

- Include in 091 combined checks. Account policy unchanged; no new user-visible behavior.
