# 096 — Delete a saved check-in

Status: done · starting commit `3e78f90` (then the tip of origin/main); merged into local main as `5caf9f8`, not yet pushed

## Outcome

In Progress → Body, choose the exact check-in, including an already synced one. A
confirmation shows the selected row (date and visible measurements) with Cancel and
Delete. Only confirming removes it. The list and body summary update from the remaining
rows. If offline, hide the row and keep its deletion queued through restart; it must
not reappear on refresh. The server-backed history reflects the deletion after sync.
No editing, bulk selection, export cleanup, or real-record operation in this task.

## What is already there

The Android button and DAO both restrict deletion to pending uploads; check-ins sync
on save. Task 048 already added the ID-only queue, refresh filtering, and concurrency
guard. The repository's backend migration defines owner-only deletion and the current
client filters by row ID and bound user. Do not broaden server permissions or add a
new schema unless verification shows an actual requirement. Hosted behavior is unverified.

## Plan and review checkpoints

1. Preserve the current working changes; isolate this feature from the unreleased batch
   while keeping the task 048 prerequisites. Record the actual build base here.
2. On synthetic data, reproduce that deletion rejects an already synced row. Add a
   regression test first. An old race test intentionally expects the upload to win;
   retain its ordering coverage and explicitly update its expected product behavior.
3. Allow the existing ID-only deletion path for a selected saved row. Add confirmation
   and preserve explicit pending sync/failure reporting. Leave ownership and row
   filtering unchanged. Check that stale refreshes and retries do not restore it.
4. Verify Cancel, one-of-two same-day rows, synced delete, summary recompute, offline
   restart/retry, and sync replay. Test backend ownership and confirmed removal in an
   isolated dev backend if available; never use real health records for verification.
5. Hand back the exact base/commit range, the diff, commands and results, a synthetic
   screen capture if available, and what remains unverified. Keep commits focused and
   flag sync behavior for review. No push, phone install, or real-data deletion in
   this checkpoint. Verify and resolve the existing release hold before delivery.

## Current checkpoint

- Isolated from the published base; the unpublished main commits and working changes were left alone.
- `525b61e`: built the test APK offline and reproduced the rejection of a synced row on the isolated emulator. The assertion failed at the delete call, before the fix.
- Implementation widens only the existing ID-based local deletion and keeps the Room queue and backend ownership path. The Body screen confirms the selected row and shows when deletion is waiting to sync. Verification underway.
- Offline build, Android lint and JVM tests passed. The isolated data instrumentation suite passed: 38 passed, 3 unrelated live transport cases skipped. The synced-row regression passed unchanged. Existing tests now verify deletion during upload and distinguish queued deletion from a repeated tap.
- The isolated Maestro flow `e2e/isolated/delete-check-in.yaml` passed: Cancel retained the selected entry, confirm removed only that entry, and force-stop/relaunch retained the other entry plus pending-sync status. The app's body summary showed the remaining measurement. This run was on the implementation diff, before its commit. The flow requires a clean disposable app profile and is intentionally outside the default suite.

## Review and handoff

- Review the exact diff from `3e78f90`, including the red-only test commit `525b61e`. The synced deletion test uses a fake transport. The UI flow has no account and verifies an offline deletion/restart; these checks complement each other.
- Production configuration, a live server deletion, independent review, and phone delivery were not verified. No production data, main checkout code, or remote branch changed. Existing rollout hold remains.

## Lead review (2026-12-20)

- Re-ran red/green: `525b61e` fails at the delete call; `2eb6618` data suite 38 passed, 3 skipped.
- Gap found: the isolated UI flow deleted only unsynced rows ("waiting to upload"), which
  could already be deleted before 096, so it did not prove the synced case. Replaced it with
  `e2e/delete-synced-check-in.yaml` in the standard suite: on the dev build signed in as the
  synthetic test account it saves a check-in, waits for the upload, cancels once, deletes,
  waits for the server confirmation and relaunches. Before 096 it fails (no Delete on a
  synced row). The isolated flow is removed.
- Live check: flow passed; querying the dev server as the synthetic account found no
  check-in left for that day. Merged data suite: 42 tests, 0 failures, 3 skipped.
- Merge: F037 collided with a different feature on main; renumbered F041.
- The test emulator had been signed out since task 095; it is signed in again as the
  synthetic account.
- Not verified: the owner's phone (held with phone builds).
