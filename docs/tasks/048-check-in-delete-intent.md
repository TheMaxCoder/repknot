# 048 — Remember check-in deletion until the server confirms it

Status: ready · starting commit: (fill in when started)

Source: [weekly review 2026-11-28](../reviews/2026-11-28.md) finding 1, a follow-up to task 040
item 1 (weekly review 2026-11-18), which narrowed but did not close the gap.

## Problem (checked in code by the lead)
- `CheckInUploads.delete` removes the local row (`deleteLocal`, pending rows only), then tries
  `remoteDelete` once and swallows any failure. If an earlier upload reached the server but its
  acknowledgement was lost (row still `pending` locally), and the delete happens offline, the
  server copy survives. The next sync's `CheckInDao.replaceCache` brings it back as an uploaded
  (`pending = 0`) row, which the phone can no longer delete.
- `SessionSync.refreshAndPushLocked` calls `checkIns.replaceCache(...)` outside the
  `CheckInUploads` lock. A delete that completes between the fetch and `replaceCache` is undone
  by the already-fetched list.

## Outcome / acceptance
1. Deleting a check-in on the phone (allowed today only while `pending`) hides it at once and it
   never reappears, whether or not the server delete succeeds right away.
2. The intent persists across app restarts and is retried on every sync until the server delete
   succeeds (deleting an id the server never had counts as success); then the local record goes.
3. `replaceCache` never restores an id with a pending deletion, and it runs under the same lock as
   delete and push, so a delete cannot interleave with a refresh.
4. A pending deletion is never pushed as an upsert.
5. Tests: (a) offline delete after a lost acknowledgement, then a sync whose fetch still contains
   the row: the row stays hidden and the remote delete is retried; (b) delete while a refresh is in
   flight; (c) migration test for the schema change; (d) restart persistence (DAO level).

## Plan (lead's suggestion; the implementer may refine)
- Add `deleting INTEGER NOT NULL DEFAULT 0` to `checkins` (Room version 10 → 11, explicit
  migration plus `MigrationTest` case; see memory note: the phone holds real data).
- `delete`: mark `deleting = 1` (pending rows only), try remote delete, on success delete the row.
- Every read the UI uses (`observeAll`, `all`) and `pending()` exclude `deleting = 1`.
- `CheckInUploads.push` first retries remote deletes for `deleting = 1` rows, then upserts.
- `replaceCache` keeps `deleting = 1` rows and skips server rows with those ids; call it through
  `CheckInUploads` under its lock (or give the refresh the same mutex).

## Review flags
Sync/deletion logic and a schema migration on a table that holds real check-ins: flag both under
`Review:` in commits.

## Progress
- 2026-11-28: task written from the weekly review triage; not started.

## Handoff
Next action: implement per the plan (a good candidate for `scripts/delegate`), then run
`scripts/check` and `:data:connectedDebugAndroidTest` on the emulator.
