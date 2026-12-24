# 106 — Timer in the Log button, large comparison table

Status: done · Starting commit: `b6e5e0a` · Branch: `main`

## Outcome
The in-progress logger the owner chose on 2026-12-24 after a day with task 105: the Log button is the
rest timer, the middle is a large Last / Today table, a finished exercise stays up until the rest
target or a tap, and the exercise list pulls down from the progress line. Quick input is gone and
the app uses Google Sans Flex.

Visual reference (ignored by Git): `work/ui-exploration/glossy-background.html`, left phone, mode
"Plain, as now". Its numbers are invented and its colours are samples: use the theme. It resets the
controls when you change exercise; the app must not. The background itself is task 107.

## Owner decisions (2026-12-24)
- Timer in the button with the calming wave; a large table in the middle; swipe-only controls, no arrows.
- Progress line at the top, no horizontal swipe on it; nothing swipeable near the bottom edge, so
  Android's app-switch swipe works. Free strip under the button.
- After an exercise's last set its comparison stays; the next exercise opens at the rest target or on tap.
- One exercise list in workout order: finished ones dimmed and checked in place, a thin line after
  the finished run. No separate lists. Pull down in the middle, or tap the line.
- Swipe sideways on the title and table changes exercise.
- Coach notes stay out of the main screen; they are in the exercise sheet.
- Remove Quick input. (Task 094's agreed default keeps its rest action and points the owner to the
  exercise note with the existing dictation.)

## Scope
Out (do not modify): Room schema, DAOs, sync, `docs/features.json`, `docs/status.md` (lead), alarm and
notification code, Home, History, Progress, preview, `WorkoutEditor`, the finished and conflict
screens beyond the shared font, `RestCountdown`. No new dependency.

## Step A — font, Quick input removal, exercise sheet
1. Font: copy `/tmp/tmp.UcBfNUR0JL/google_sans_flex.ttf` to `android/app/src/main/res/font/` and
   `/tmp/tmp.HlWi38kv9m/OFL.txt` to `docs/licenses/google-sans-flex-OFL.txt` (weight axis 300–700,
   Latin subset, made with fontTools; say so in a line in the README's licence part, or
   `docs/licenses/README.md` if it has none). One `FontFamily` with `FontVariation.weight` for Light, Normal,
   Medium, SemiBold and Bold; a `Typography` that applies it to every Material style; figures
   tabular (`fontFeatureSettings = "tnum"`) app-wide. Raw `Text(fontSize = …)` must inherit it.
2. Remove Quick input: `QuickInputDialog.kt`, `QuickInputOwner.kt`, `QuickInputStore.kt`, their tests
   and strings, `e2e/quick-input.yaml`, `e2e/common/open-quick-input.yaml`. Do not delete, read or
   migrate the files it saved on the device. Keep the dictation code: it moves under the exercise note
   field (`VoiceInput`), appending to that note's draft; typing keeps working without permission.
3. Exercise sheet, new rows: `Rest target 3:00` (tap = `toggleRestTarget` for this exercise, value
   updates in place); directly under it, only while `currentRestAction` offers it for this exercise,
   `Add 30s to this rest` / `Undo extra 30s` with the target it leads to (same rules, persistence and
   upload recording as today: `changeCurrentRest`); `Session notes` (same dialog as today); the
   existing "last two sessions" cue as a quiet line, without dismiss.
4. Flows: `current-rest.yaml` and `edit-during-rest.yaml` use the sheet rows instead of Quick input;
   `exercise-note-draft.yaml` still passes. Decision and architecture text that names Quick input.

## Step B — the logger screen
Layout, top to bottom (412 × 915 dp): progress line (44 dp touch height, elapsed minutes at its end),
header (name with chevron → exercise sheet; `Set 2 of 3`, `Done`, Undo or Editing/Cancel at the end;
Light day label stays), error text, middle, controls (one row, about 112 dp), button (84 dp), free strip of
`max(24.dp, mandatory system gesture inset)`.

Middle
- Plan line: reps, RIR, load. Column heads: Set · `Last, 4 days ago` · Today. No history:
  `No previous session`. Ages: today, yesterday, `N days ago` to 30, then the date (`previewDate`).
- One row per set, `max(planned, last, logged)` rows, each up to 100 dp and at least 48 dp; the table
  scrolls only when rows at 48 dp do not fit. Large value (reps, or `45s`), small `1 RIR` beside it.
- A set's load shows in small text under its RIR when it differs from the plan line's load, or when
  the plan has none. Never hide a differing load or unit. Bodyweight: `BW` in the plan line.
- Today keeps SetDelta colour and arrow, saved sets only. The set to log next has a faint tint.
- TalkBack: one sentence per row with last, today and better/same/below.
- Pure text and row building goes in `LoggerTable.kt` with JVM tests, including mixed loads, mixed
  units, no plan load, timed, bodyweight, more sets than planned and no history.

Gestures on header + middle (first 9 dp decides the axis)
- Down: the list follows the finger and opens past 70 dp, only when the table is scrolled to its top.
- Sideways: content follows; past 60 dp the next or previous exercise in workout order opens; at the
  ends it resists and returns. TalkBack custom actions for next and previous. Do not exclude the
  system back gesture here.
- Changing exercise keeps each exercise's unlogged values and never touches the running rest.

Exercise list (replaces the workout sheet)
- Slides from behind the progress line over a scrim; closes by swipe up, tap outside, Back or
  choosing. Content description of the line stays `Show all exercises`.
- Every exercise in order. Finished: check instead of number, dimmed, its reps at the end. Current: accent and
  `2 sets left`. Others: `3 sets, 20 kg` (or without load). A thin line after the finished run only when all
  finished ones come first. Tap opens it, finished ones too (extra sets).
- Below: Edit workout, Finish workout; quieter: Light day, Discard (same conditions as today).

Controls
- One row: weight · reps (largest) · RIR. No chevrons. Swipe steps one per 24 dp, same step rules and
  haptics, tap types. A faint tick ruler under each moves with the finger and brightens while
  swiping. Bodyweight has no weight. TalkBack stays adjustable. Draft comparison colour and arrow on reps stay.
- Only this row excludes the system back gesture.

Button
- `Log set 3` at the start (long names shrink, max 2 lines), elapsed rest at the end (about 34 sp).
  A fill grows from the left with `restProgress`; its edge is a wave whose height falls to zero as
  the target nears. At the target the whole button turns warm (`RestOvertime` family) and the time
  counts on. No rest: plain, label centred. Text contrast at least 4.5:1 on every fill.
- Never disabled by rest. Animation stops with system animations off, off screen and past the target;
  only the button reads the clock. TalkBack: label, elapsed, target or time over (not announced each second).
- `RestWave.kt` and the full-screen wave go.

Holding a finished exercise
- When a log reaches the exercise's planned sets (rule `afterLog`), stay and hold. Controls are
  replaced by: `Up next`, name, `20 kg, 3 sets of 8–10`, `Then Cable fly, Triceps pushdown` (max 2
  lines). Button: `Go to Incline press`, still timing.
- The next exercise opens on tap, or when the rest reaches its (possibly extended) target or is no
  longer running, checked also on return to the app. Not while a sheet, dialog, the list or a set edit is
  open: then as soon as it closes.
- Any manual move, or choosing the exercise in the list, ends the hold for good; choosing the held
  exercise itself shows its controls for an extra set.
- Nothing unfinished: controls show `All sets done`, button `Finish workout` without a timer, same confirmation. The
  comparison stays and nothing switches by itself. This replaces the big all-done screen.
- A recreated screen or restarted app lands in the same state: held while the rest runs, otherwise on the next exercise.
- Undo (7 s) is in the header during a hold and brings back the set's values.
- The button ignores taps for 400 ms after its action changes for any reason, including the automatic
  switch, so a tap on `Go to …` at the target never logs a set.
- The hold and switch rule is a pure function in `ExerciseSelection.kt` with JVM tests: every case above.

## Flows
`logger-advance-undo` (hold, Undo, Go to), `remaining-exercises` (list by tap and by pull, finished one
marked), new `logger-swipe-exercise` (sideways both ways, values kept), `edit-from-all-done` and any other
flow that used chevrons, the workout sheet or auto-advance. Keep what each flow proves.

## Lead checks
Screens at default and large font, app-switch swipe on the emulator with gesture navigation, the
automatic switch in the background, features.json, change review.

## Progress
- Step A done (2026-12-24): Google Sans Flex app-wide; Quick input removed; rest target, extra
  30 s, Session notes, the earlier-sessions cue and dictation are in the exercise sheet.
- Step B done (2026-12-24): timer button, large set table, one-row swipe controls, hold and
  automatic switch, pull-down list, sideways swipe, flows and docs.

## Decisions and discoveries
- Dictation keeps its 500-character cap for the transcript result (`DICTATION_LIMIT`); typing a
  note is not limited. While dictating, the note field and Save are locked.
- The rest rows act on the rest they are drawn for. The extra-time row says
  `This rest becomes 3:30` (or `3:00` for Undo); the target row always shows the saved target.
- The sheet's cue follows the logger's rule: before the first logged set, not beside a coach note.
- Session notes is in both the exercise and the workout sheet until Step B replaces the latter.
- Step B dropped the logger's coach note line, cue and rest-target tap; all are in the sheet.
- A hold starts from the newest set's `loggedAt` as the screen sees it, not from the delayed
  Undo event, so no frame offers an extra set in between.
- An extra set on a finished exercise holds again, as `afterLog` moves on from it too.
- With nothing unfinished, choosing an exercise shows its controls for an extra set; the list
  then holds Finish.
- Exercise names keep their own spelling in `Go to` and `Then` (lead review: guessing which first
  words stay capital from a word list breaks on names it does not know).
- A started exercise that is not on screen shows its sets left in the list, not its plan (lead
  review: the spec's wording missed that case).
- A set without a load beside a plan that has one says `no load`. A bodyweight exercise without
  a planned load shows `BW` in the plan line.
- Under 600 dp of height (landscape, split screen) the whole column scrolls; the spec covered
  portrait only.
- Callbacks to local functions are lambdas, not `::name`: such references compare equal across
  recompositions, and swipes acted on the first exercise until this was changed.
- Two "type your message" dictation hints now say "Type instead".

## Verification
- Step A: `:app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug :data:lintDebug
  :app:testDebugUnitTest :data:testDebugUnitTest :domain:test` passed, as did `check-docs`,
  `test-e2e-evidence`, `test-code-map`, `check-code-map`, `test-ui-storage`, `check-ui-storage`.
- `scripts/check` stops at feature validation: F022 and F025 name the deleted
  `e2e/quick-input.yaml` (lead's edit).
- `scripts/e2e` with `current-rest`, `edit-during-rest`, `exercise-note-draft`: 3/3 passed.
- Emulator, font scale 1.0 and 1.3: Home, logger and exercise sheet use the font, nothing clips;
  the sheet's set values wrap to two lines.
- Not verified: dictation with real speech (needs the phone).
- Step B: `scripts/check` passed; full `scripts/e2e` on `9e8f6af` (last `android/` change), 16/16
  passed. Six touched flows also passed while building.
- Emulator, gesture navigation (already its mode): a swipe along the bottom edge switched apps
  and left the workout unchanged. Seen by hand: a held exercise waited under an open sheet past
  the target and switched on closing it; it switched on return from Home; a force stop and a
  rotation during a hold kept it; font scale 1.3; bodyweight; editing; all sets done.
- Not verified: TalkBack by ear, system animations off, split screen, a timed set on screen
  (JVM tests only), the phone itself.

## Handoff
- Done on `8e9e69e`: `scripts/check` passed, `scripts/e2e` 16 of 16, last change review without findings.
  Next: install on the owner's phone (it was not connected), then the owner's look in the gym; push on their word.
- Change reviews: `docs/reviews/push/2026-12-24-470832e.md` and `2026-12-24-cf02864.md`; findings triaged there.
- Lead: update the `docs/features.json` checks and entries for Quick input, then rerun
  `scripts/check`.
- Lead: add `e2e/logger-swipe-exercise.yaml` and the new behaviour to `docs/features.json`,
  check screens, then run the change review from `b6e5e0a`.
