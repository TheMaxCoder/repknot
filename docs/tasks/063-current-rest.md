# 063 — Extend just this rest

Status: done · starting commit `9eeb1dd23bc21c3285ece0573dcf67cee6f787f2` · integrated on top of 062 (`b9355fc`)

## Outcome and scope

M6 of [051](051-portable-coach.md). An explicit tap adds 30 seconds once to a running rest, with undo before the original deadline. Never change rest defaults or the log, never queue commands. Only show for the selected exercise's own latest set. Unrelated exercises keep normal timing.

## Delegated step A

Only new android/app files CurrentRest.kt and CurrentRestTest.kt in com.repknot.app. No UI/wiring yet. Inspect WorkoutTiming, WorkoutViewModel and existing app test fixtures. Implement small pure Kotlin functions to:
- Derive a current rest key from in-progress session, latest set (unique latest timestamp, fail closed on ties), session id, set id, session exercise id, exercise id, loggedAt, and base rest target from real overrides/program. Reject invalid data. Only support base targets in 1..870 seconds.
- Represent a single extension by that key. Given key captured at dialog opening, latest key, selected session exercise id, current wall millis and active extension key, return availability of Add or Undo or neither. Require exact key and exercise match and clock in [loggedAt, original deadline). No stacking or extension after expiry, reject overflow. Undo only exact active extension. Do not interpret any text.
- Derive effective overrides map (input untouched) for existing restAlertPlan and rest rendering: only matching active extension applies +30 once, including during overtime for consistent display, never a stale key. UI will clear state on key change.
- Unit tests in app JVM include real restAlertPlan, undo, changed set, exercise, target, finish, wrong selection, ambiguity, expiry boundaries and clock rollback before set. Run scripts/check. Report public API for wiring.
No edits to task/docs/features, no git staging/commit, private files, device or network access.

## Delegated step B

Integrate CurrentRest from step A with task 062. Only edit app Kotlin/strings and JVM tests plus new e2e/current-rest.yaml. No commits, docs, staging, features, private files, device or network. Run scripts/check.
- In Quick input, above the text choices, a compact "Add 30s to this rest" button only for eligible selected exercise and only on Exercise question with empty draft. Change to "Undo extra 30s" while active. Stay in dialog, show target m:ss and use Close instead of Cancel when no draft after timer action. Use existing local clock tick, revalidate wall time, captured key and expected action on click. No command from text. No new permission.
- Keep one applied extension in app-private local preferences separate from rest defaults (use existing AppSettings pattern or a tiny dedicated helper). Restore across process restart only on exact key match. Clear on changed key, undo, finish, discard or new set. Avoid clearing during transient loading. Never store pending commands. Keep default rest toggle working from BASE value, clearing any extension. Feed the same effective overrides to footer, editor, IME strip, alert and countdown. Do not modify workout records, default target or sync. No new dependencies.
- Test persisting and restoring identity, stale data rejection. Add offline Maestro flow start, log, add, undo, add, close, restart check still applied, log second set check resets, discard. Use accessibility labels. Ensure quick-input flow still works. Lead reviews and runs device checks.

## Progress, verification and handoff

Step A and B implementation reviewed. Seven JVM cases include restoration
across loading, base override changes, ambiguous sets, expiry and undo.
Step B stopped after its isolated build, so the lead added the device flow.
The initial integration grouped the rest button with the category radio buttons.
Moved it above that group for accessibility. Long drafts hide timer actions.
The preference holds only an applied set identity, with no command or text.
The saved base target stays unchanged. Reject actions once the original
deadline has passed, even if the extended timer is still running.

scripts/check passed before and after the grouping edit. The integrated
python3 -B -m unittest discover -s scripts/coach-eval passed 19 tests.
scripts/e2e passed all seven flows in airplane mode before the grouping edit.
After the edit, scripts/e2e e2e/current-rest.yaml passed again offline.
Inspected the dialog and footer on the synthetic emulator. Original workout,
exercise and set digests matched after the run. Stopped the emulator. No owner phone,
live delivery, notification firing at the exact deadline or screen reader
behavior verified. The flow checks the synthetic program's normal whole-minute
targets. No change to permissions or backend. See 051 for remaining M6 work.
