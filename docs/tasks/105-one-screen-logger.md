# 105 — One-screen logger

Status: done · Starting commit: `126b644` · Branch: `main` (not pushed; on the owner's phone since 2026-12-24)

## Outcome
The in-progress workout is one full screen the owner can use without scrolling: comparison table on
top, rest wave and a quiet clock in the middle, swipeable reps, weight and RIR above an anchored Log
button and workout line. It replaces the scrolling card, the ⋯ menu, Up next, the remaining-exercises
button and the footer. Everything the old logger could do is still reachable.

Visual reference (ignored by Git): `work/ui-exploration/clock-balance.html` at its default 48%.
Rendered: Rest, Overtime and Home at the top of the page. Its header buttons and size slider are demo
tools. Its colours and step constants are samples: use the app theme and real state.

## How it is used
Log → rest → hear the chime → lift without touching the phone → log. Sometimes several sets are logged
back to back. Between sets the owner reads the top rows. So: no Ready step, Log is never disabled by
rest, and the top rows stay visible.

## Owner decisions (2026-12-24)
- Layout A / Split, small clock, auto-advance with Undo, as in the reference.
- Coach note: one quiet line above the clock until the exercise's first set is logged; full text in
  the exercise sheet.
- Weight step: plates by 1; other weights walk through those logged before, then 0.5 kg. See Load step.
- Up next and Show/Hide remaining exercises are removed. Quick input and Light day stay, in sheets.

## Scope
In: the in-progress logger, its two sheets, the supporting pure functions, e2e flows, docs.
The finished, pushed and conflict states keep today's screen (`SessionScreen`), minus Up next and the
remaining-exercises button; Previous/Next exercise stays there.
Out (do not modify): Home, preview, `WorkoutEditor`, History, Progress, Room schema, DAOs, sync,
`docs/features.json` (lead), notification and alarm code, any new dependency.

## Behaviour
### Top (never scrolls away while resting)
- Exercise name with a chevron (opens the exercise sheet). Right: `Set 3 of 4`; `Extra set` past the
  plan; `Set 2` when the exercise has no plan. `Light day` shows beside it on a light workout. For 7 s
  after a log this spot is an **Undo** button.
- Table: columns Reps, RIR, unit; rows Plan, Last, Today. Position n in a row is set n, so values
  line up under each other. Slots = max(planned, last, logged); shrink text above 3 and above 4.
- Today holds saved sets only. A prefill is never shown there. Empty slots are `–`.
- Today's reps carry the existing `SetDelta`: colour plus ↑ or ↓; SAME and NONE have no mark.
- Load: one number when all sets share it, otherwise each in order (F048). Header is the unit; a value
  in another unit carries its own. Bodyweight shows `BW`. Timed sets show `45s` in the reps column.
  A substitute's plan load is `–`. No history: the Last row reads "No previous session".
- TalkBack: one spoken sentence per row, with "better/same/below last time" for Today.
- Errors (`vm.error`) show under the table.

### Middle
- Rest wave: fills the whole screen behind the content from the bottom, `restProgress` high, wavy top
  edge, full at the target. Reuse the phase approach in `WavyProgress.kt` (stops with animations off).
- Clock: elapsed `restText`, about 44 sp, light weight, smaller than reps. Under it a bell and
  `Target 3:00`; a tap calls the existing `toggleRestTarget` for the rested exercise. When another
  exercise is on screen, the line names the rested one: `Bench press · Target 3:00`.
- Past the target it keeps counting, turns warm and says `0:20 over`.
- Notification, chime, extension and the 15 minute cut-off are unchanged. No rest: no clock.
- The one-line slot above the clock: the active coach note, else the existing exercise comparison with
  its dismiss button. Gone after the first logged set. Tapping a note opens the exercise sheet.

### Bottom (anchored)
- Reps large, full width. Below, weight and RIR side by side. Bodyweight has no weight control.
- Each is one control: swipe sideways or tap a chevron to step; tap the number to type it in a small
  dialog with the system keyboard. Typing keeps today's rules (`parseSetInput`: half reps, comma).
- Steps: reps 1, RIR 1 (0 to `max(10, saved)`, starts at 1), weight by Load step. Never below 0, reps
  never below 1 by stepping. Empty reps step up from 0. Haptic tick per step.
- A swipe starts after 9 dp sideways, 30 dp per step (23 dp for the half-width ones), gives up when the
  finger moves mostly vertically, and restores the start value if cancelled. The controls and the
  workout line exclude the system back gesture.
- TalkBack: value and unit are announced and adjustable; chevrons are "More reps", "Less weight", etc.
- After the draft is changed, an arrow beside reps previews the comparison. Untouched prefill: none.
- Log button: `Log set 3`. It ignores taps until the set is stored and for 400 ms more, so a double tap
  cannot log into the next exercise.
- Workout line: one segment per exercise, the current one split by set, elapsed minutes at the end.
  Tap opens the workout sheet; swipe goes to the next or previous exercise (also as TalkBack actions).

### Logging, advancing, undoing
- `afterLog(loggedId, exercises)` in `ExerciseSelection.kt`, pure:
  - logged exercise has no positive target, or is below it → stay;
  - else the next unfinished exercise after it, wrapping round → open it;
  - none unfinished (`remainingExercises` rule, no target counts as 1) → all done.
- A recreated screen with no valid selection applies the same rule to the newest logged set.
- Undo deletes that set (`deleteSet`), returns to its exercise and restores the values as they were.
  Rest falls back to the previous set by itself, because it derives from the newest logged set.
- All done: full wave, total sets, `Finish workout` in the Log position. Finish keeps its confirmation.
  Opening an exercise from the line or list returns to the logger, so extra sets stay possible.

### Exercise sheet (tap the name)
Plan line, "Instead of …", date of last time, coach notes (full), table of set / last time / today;
each logged set keeps `Set N actions` with Edit and Delete, and shows its set note. Then Undo last set,
or Swap exercise when nothing is logged; exercise note; Quick input.
- Edit closes the sheet and loads the set into the bottom controls: position reads `Editing set 2`
  with Cancel, the button reads `Update set`. The set keeps its unit. Only a correction, deletion or
  Cancel ends it, never a timer write (F031).

### Workout sheet (tap the line)
All exercises with plan and set segments (finished ones too); tap opens one. Then Edit workout, workout
note, Light day, Discard (same rule and confirmation), Finish workout.

### Kept
- An unfinished draft survives switching exercise, the editor, rotation and Home and back; it does not
  follow a replacement (F030).
- Small screens and large fonts: Log and the workout line stay put; the rest scrolls if it cannot fit
  (check 320 dp wide, and font scale 1.5).

## Load step
Owner (2026-12-24): plates move one by one; for dumbbells the weights used before are the reference,
because the gym only has certain ones; past the heaviest there is no reference, so 0.5 kg a step.
Exercises do not record their equipment, so the rule goes by unit, not by guessing from names.

`stepLoad(from, steps, known, unit)` in `domain`, pure; `steps` is signed and applied one at a time:
- plates: 1 per step, `known` ignored;
- otherwise move to the next heavier or lighter weight in `known`; above the heaviest or below the
  lightest move by 0.5 kg (1 lb), stopping at the heaviest or lightest on the way back in, so up then
  down returns to the same weight; with nothing known, 0.5 kg (1 lb) both ways;
- never below 0; results rounded to 2 decimals.
`known`: distinct loads recorded for this exercise in this unit, all history plus today's sets.
A weight between known ones is typed. With no weight at all, stepping opens the typing dialog.
Test: a typed value between known weights, both edges, there-and-back, empty `known`, 0, plates.

## Plan
Commit each step; `scripts/check` passes at each.
- [x] 1. Pure logic with JVM tests: `stepLoad`; `setDelta` split so a draft can be compared with a
      previous `PastSet` (the old signature delegates); `afterLog` and the recreate rule; table model
      (`app/LoggerTable.kt`) for every case under Top. Extend `ExerciseUi` with plain data only.
- [x] 2. Logger screen: `ui/LoggerScreen.kt`, `ui/LoggerControls.kt`, `ui/RestWave.kt`. The view model
      reports the stored set (id, exercise, draft values) so Undo and advance wait for the save.
- [x] 3. `ui/LoggerSheets.kt`; remove what the logger no longer uses, with its strings.
- [x] 4. e2e: update the flows below, add `e2e/logger-advance-undo.yaml`.
- [x] 5. Docs: `architecture.md`, `decisions/navigation.md` §2, code map (`--confirm`).

Colours: the wave uses `primaryContainer`, Log uses `onPrimaryContainer` with `primaryContainer` text.
Up, down and overtime are fixed light tones in `ui/theme`, since a dynamic palette cannot promise them.

## Verification
- Worker, JVM: step 1 rules, each with a test that fails without the rule.
- Worker, emulator: `scripts/init`, then the touched flows with `scripts/e2e`: current-rest,
  edit-during-rest, logged-set-survives-kill, quick-input, replace-draft, start-and-discard-workout,
  time-budget, workout-review, remaining-exercises (rewrite for the workout sheet) and the new one.
  Screenshots of rest, overtime, all done, both sheets, at default size, 320 dp and font scale 1.5.
- Lead: full `scripts/e2e` on the final commit, `scripts/check`, change review, feature entries.
- Owner, later: swipe feel, readability in the gym, chime on the phone.

## Known, unchanged
Last shows the most recent session even if it was a light day; arrows compare with the last non-light
one. Existing behaviour, kept.

## Progress and discoveries
Steps 1–5 are built. Choices made for gaps the task left open:
- Steps 2 and 3 are one commit: the screen needs its sheets and the old card to go together.
- Auto-advance happens as soon as the set is on screen (the mock-up waits about 0.5 s).
- The table's header unit is the unit of the next set (`Load` for bodyweight). Other units carry
  their own, `?` marks a load with no recorded unit, and added bodyweight shows as `BW+n`.
- A draft is dropped when the exercise's set count or the prefill's unit changes. An edit in
  progress stays with its set if another exercise is opened. `Update set` with unchanged values
  just ends the edit.
- Undo last set (sheet) also restores that set's values into the controls.
- The reps, clock and all-done numbers grow with the font setting only up to 1.2.
- A typed dialog accepts OK only for a valid value (the old fields failed at Log time).
- The finished screen picks the newest logged exercise; its selection is no longer shared with
  the logger.
- Label and Reps columns are 20% and 32% (mock-up 18% and 34%) so `Today` fits at large fonts.
- Coach-note layout was checked with a temporary local note on the synthetic emulator (removed
  afterwards); the synthetic account has none.
- Landscape keeps the table, Log and line, and scrolls the controls in the little space left.
  Not a target; noted for the lead.
- A saved rest target on the emulator changes the time-budget estimate, so `time-budget.yaml`
  fails if one is left set (seen once after manual testing; cleared, then passed).

Fresh review, reproduced on the emulator before fixing (red flows in `a9d0353`):
- Edit from the all-done screen did nothing and surfaced later → it opens the set's exercise
  (`e2e/edit-from-all-done.yaml`). Undo last set in the sheet does the same.
- A double tap on Update set with unchanged values logged a set → the bottom button ignores a second
  tap for 400 ms, whatever it currently does (`e2e/update-set-once.yaml`).
- An unsaved exercise note was lost with its sheet → kept (`e2e/exercise-note-draft.yaml`).
- The editor's rest strip lay under the system navigation bar → inset. No flow can see this; compared
  by screenshot before and after, with gesture and 3-button navigation.
- Kept as is: an imported set with added bodyweight cannot be corrected or re-logged (same as before);
  the back-gesture exclusion may not cover the very top of the reps control (Android allows 200 dp).

## Verification run (worker)
- `scripts/check`: BUILD SUCCESSFUL (new JVM tests: LoadStep, LoggerTable, LoggerDraft, afterLog
  and recreate rule, comparison of an unlogged set).
- `scripts/e2e`, per flow, all pass: current-rest, edit-during-rest, logged-set-survives-kill,
  quick-input, replace-draft, remaining-exercises, workout-review, time-budget,
  start-and-discard-workout, logger-advance-undo. The full suite was not run.
- Emulator by hand: swipe on each control, vertical drag and cancelled swipe, chevrons, auto-advance,
  double tap on the last planned set, Undo, edit, draft across exercise switch, Home and rotation,
  relaunch after the last planned set and when all done, rest and overtime, 320 dp and font 1.5.
- Not checked: haptics, TalkBack, animations switched off, the chime, a physical phone.

## Verification (lead)
- `8e8f378`: `scripts/check` and the full e2e suite, 16 of 16.
- Final Sonnet review: [report and triage](../reviews/push/2026-12-24-8e8f378.md).
- After its fixes: `scripts/check`, and on `01ed5b4` the full e2e suite, 16 of 16. A Sonnet review of
  only the fixes found nothing ([report](../reviews/push/2026-12-24-01ed5b4.md)).

## Handoff
Next: the owner decides on the push. Installed on the phone at the owner's request; not opened or driven there.
Owner, on the phone: swipe feel, reading it in the gym, chime, weight steps on dumbbells.
