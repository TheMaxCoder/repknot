# 109 — Home as a dashboard, no bottom tabs

Status: in progress · Starting commit: `379bcab` · Branch: `home-dashboard`

## Outcome
The screens around the logger are redesigned as the owner approved on 2026-12-25: one Home that
says what to do today and what is stalled, with the other pages reached from what they are about.
The logger is unchanged except for one link in its exercise sheet.

Visual reference (ignored by Git): `work/ui-exploration/home-dashboard.html` and
`work/ui-exploration/mockups/*.png`. Their numbers are invented and their colours are samples: the
app keeps wallpaper colours, its glass cards and Google Sans Flex.

## Behaviour
### Navigation
- No bottom tab bar. Home is the root; other pages push on one back stack: Body, Strength, Exercise,
  Past weeks, Workout, Settings, Coach brief. System Back pops. A page opened from the logger pops
  back to the logger. The logger takeover, its Back-to-Home and the reminder's precedence stay.
- The Settings gear (with the signed-out dot) is on Home only.

### Week
- Monday to Sunday. A program workout is done this week when a recorded, not-in-progress session
  (light ones count) of this program key, any version, has its date in the week.
- Suggested today: none on Sunday (rest); otherwise the first workout, in program order, with the
  fewest sessions this week. Monday therefore always starts at the first one.
- The week strip shows one box per program workout in order: done boxes show the weekday, the
  selected or suggested one says "Today", the remaining ones show the following weekdays up to
  Saturday while days last. Tapping any box selects that workout for today; tapping it again, or
  system Back on Home, returns to the day's own card.
- A current workout (running, finished but not Done, or in conflict) takes precedence: the main
  card is that workout and the boxes offer no Start (a done box still opens its workout) until it
  is Done or discarded, because Start refuses while one is current.

### Home, top to bottom
1. Header: weekday, date and "n of m done", "past weeks" link; "Coach" button when a brief exists
   (accented while unseen); a quiet cloud-done mark only when the account is positively signed in
   (not loading or unconfigured) and nothing is unsent: no unpushed workout (the current finished
   one included), conflict, pending check-in or queued check-in deletion.
2. Existing exception rows (conflict, refused, failed or waiting uploads), only when they apply.
3. Week strip.
4. Check-in card when due (reminder days, before noon, not yet logged), opened by the reminder or by
   the waist card's "Check in"; otherwise the waist card (tap: Body).
5. Strength card: "Holding" or "Slipping"; how many of today's lifts are ready to move up and which
   are slipping, or the dip alert's wording when there is one (tap: Strength). "Slipping" only with
   a dip alert that is not just a notice, or two or more lifts in "Needs a look".
6. One main card:
   - workout running: elapsed time, progress segments, current exercise and set, Resume;
   - finished but not Done: title, "See the workout";
   - a workout finished today: what went up or down, "See the workout", tomorrow's workout. Each
     exercise compares its top set with last time's: heavier or lighter ("+2.5 kg"), else more or
     fewer reps ("+1 rep"; seconds when timed), else "same"; "first time" with no earlier one;
     a light day compares nothing. The Workout screen's marks use the same rule.
   - Sunday: rest day, week summed up, coach's weekly note when there is one, tomorrow's workout;
   - otherwise the selected workout: name, usual minutes (median of its last 4 runs), Reorder,
     one row per exercise (sets × reps, last top load, "go up" / "slipping" / "coach note" marks,
     tap: Exercise), and Start at the bottom.
   Tapping a box always shows that workout's card with Start, also on a done day or Sunday.
- Home fits one phone screen with a five-exercise workout; it scrolls only when it cannot.
- Usual minutes show only when at least 5.

### Editing before Start
- "Reorder" opens the existing editor on a draft of today's workout; closing it returns to Home,
  which shows the draft with "Reset". Start creates the session from exactly what Home shows.
  The draft is dropped when another workout is selected, the date changes, or the program version
  changes (the existing message shows), and the editor and its removal undo are cleared with it.
- The local date is read again on resume and at midnight. Every Start, edited or not, checks under
  the action lock that the date, program version, selected workout and draft on screen are still
  the current ones; otherwise it starts nothing.

### Waist flag
- From the last 4 weeks (at least 4 readings over 14+ days): rising above 0.1 cm a week "Up", within
  ±0.1 "Flat for N weeks" (exactly −0.1 counts as going down, as in the 12-week verdict), else "Going down" with the long-trend goal date. N is 4 (3 when no reading is three weeks old yet), or a longer
  window up to 12 that has a reading at least N-1 weeks old and reads the same; the first window
  that does not ends the count. "Up" shows no week count. Too little recent data falls back to the existing
  12-week verdict. "Too fast" and "Goal reached" keep priority. Trend, goal date and their 12-week
  method do not change.

### Check-in card
- Two dials, weight (0.1 kg) and waist (0.25 cm), start at the last readings, dimmed. A dimmed value
  is not saved: swipe it, or tap and confirm, to set it. Save stores only set values, dated today,
  once per opening (the card shows "Saved" briefly, so a double tap cannot add a second entry).
  "Other date or a note" opens the existing dialog with the set values filled in. With no earlier
  reading a dial is empty until typed.

### Pages
- Body: status, waist chart with goal, weight chart, the existing rate, goal-date and verdict
  lines, check-ins (swipe to delete with the existing confirmation; swipe state keyed by row id,
  Cancel restores the row, "waiting to upload" and the queued-deletion line stay), Check in.
- Strength: dip alert, search, Progress's existing groups (Needs a look, Ready to move up,
  Improving, Holding steady, Not enough data yet, Not trained recently) with a small trend line and
  last top set; every recorded exercise is findable, also those Progress cannot judge. Home's "go
  up" and "slipping" marks are the "Ready to move up" and "Needs a look" groups, nothing else.
- Exercise: status and reason, best and last, "at <load> for N sessions since <date>", chart of the
  top weight over the last 12 sessions with that set's reps, coach note, and every recorded session
  (all units, light days labelled, imported notes hidden as today) with one row per set, linked to
  its workout. Calculations use comparable exposures; the list uses the full records.
- Past weeks: recorded workouts grouped by week; upload state only when not uploaded.
- Workout: one screen for a just-finished and a past workout: date, minutes, sets, upload state or
  conflict choice, notes, exercises with sets and last time (only from sessions before the shown
  one). Every action takes the shown workout's id. It is read-only: no note editing and no Light
  day switch (the owner never edits a finished workout). The current finished one adds Upload or
  Retry, Done and the review card, and has no Copy (owner removed it); any other workout adds Copy
  from the recorded snapshot. Conflict choice and refused-upload discard as today. A pure rule
  decides which actions show.
- Logger exercise sheet: "Past sessions" opens that exercise's page. Nothing else changes.

## Removed
Preview screen, "Other workouts" sheet, bottom tabs, History's and Progress's lists, the
20/30/45-minute choices (never used) and their code, the Home coach card, and the debug "Review
recent workouts" button (kept only in the `coachLab` build, whose harness taps it). The owner
approved these removals, so their flows and unit tests go with them.

## Scope
Out (do not modify): Room schema and migrations, DAOs (read queries may not change either), sync,
upload and conflict logic, notification and alarm code other than where the check-in tap lands,
the logger's layout and controls, `supabase/`, `private-data/`. No new dependency.

## Risks
| What could go wrong | Harm | Step | Check |
|---|---|---|---|
| Home offers the wrong workout around a week boundary or a skipped day | wrong workout logged | 2 | `WeekPlanTest`: Monday after a missed Saturday offers the first; a skipped Wednesday is offered Thursday |
| The check-in card saves the previous values as today's measurement | false body data and trend | 2, 4 | `CheckInDraftTest`: untouched values are not saved; `e2e/check-in-card.yaml`: Save is disabled until a value is set |
| An edited draft is lost, or starts after the day, workout or program changed | wrong sets started | 2, 4 | `HomeDraftTest`; `e2e/edit-from-all-done.yaml` reorders from Home and starts |
| Opening past sessions from the logger loses unlogged values or the open exercise | wrong set logged | 4 | `e2e/logger-past-sessions.yaml`: change reps, open, Back: same exercise and values |
| Opening an old workout while another runs changes, uploads or ends the wrong one, or a finished one cannot be Done or resolved | lost or wrong record | 2, 4 | `WorkoutPageActionsTest` (status x current x refused); `e2e/past-weeks-while-running.yaml`; `e2e/workout-review.yaml` |
| Deleting a check-in by swipe skips the confirmation | data loss | 4 | `e2e/delete-synced-check-in.yaml` confirms the dialog |

## Feature list
Mark removed (check null, passes false, as for Quick input): F001, F004, F012, F014, F016, F019,
F020, F027, F041, F048. Append new entries for the behaviour that replaces them, the waist flag,
the check-in card, the exercise page and the logger link. F003, F008, F009, F039, F042 and F049
still hold.

## Plan
- [x] 1. Domain rules with JVM tests: week plan, waist status, exercise trend
- [x] 2. Home, navigation and the draft; remove preview, sheet, tabs, time budget
  - [x] State, draft, check-in card logic, one back stack, removals
  - [x] The new Home screen
- [x] 3. Body, Strength, Exercise, Past weeks, Workout pages; logger sheet link
- [x] 4. Flows, feature list, decisions, architecture, code map
  - [x] Flows, `scripts/witness`, decisions, architecture, code map, README
  - [ ] Feature list (lead)
- [x] Lead: checks, screens, change review, full suite, merge
- [ ] Lead: install on the phone, then the owner's check there

## Decisions and discoveries
- The waist status the app had ("On track" / "Stalled") uses the 12-week trend only, so a flat
  month after a steady fall still reads "On track". The 4-week flag is added beside it.
- `todaysWorkout` stays: data tests use it to prove history rotation across sync.
- Sol reviewed the state code (2026-12-25): six fixes taken (guarded Start at the write, stale
  Reorder, two check-in forms, a draft crossing midnight, future readings, logger takeover); the
  −0.1 boundary stays, matching the existing verdict.
- Two contradictions seen on the built screens are resolved: the review card shows its own result
  only when the page's marks have nothing to compare (it counted by stricter rules), and the Body
  page shows the flag's advice instead of "On track" and no goal date while the waist is flat or
  rising.
- The owner said (2026-12-25) they never edit a finished workout or its notes, so the Workout
  screen is read-only, as the approved drawing shows and the architecture notes already claim.
- Astra reviewed the plan (2026-12-25): ten findings, all taken (wrong-workout actions, current
  workout precedence, double check-in, swipe delete, date and Start checks, the cloud mark,
  action-branch tests, feature entries, history comparisons and groups, the "N weeks" claim).
- The tapped box and the draft live only in the view model (`HomeDraft.kt`); both end with the day
  or the program version. Start rebuilds the card and compares it with the one tapped.
- "Done this week" and "finished today" go by the session's date, as the history rules do.
- The check-in card is due on reminder days before noon, also before the 08:00 reminder.
- Home as built, where it differs from the drawing or fills a gap: rows are 48 dp (touch targets)
  and the chart 84 dp, so five exercises still fit; changes read as the Home rules word them
  ("+1 rep"); the header button says "Coach note" as drawn. After noon the card is titled
  "Check-in", has Close, and stays while it holds values. A finished-not-Done workout's box is a
  done box; once a workout is done today no box says "Today". Exercise names go lower-case inside
  the strength line, except names of their own.
- The owner asked for a filled screen (2026-12-25): the card about today takes the rest of the
  height in every state, its action at the foot. Running lists each exercise's sets of planned;
  done and finished list every exercise with its change ("no sets" when skipped), ungrouped;
  Sunday lists each workout's day and minutes. A row whose values do not fit beside its name puts
  them under it.
- The waist flag's windows include the day N weeks back, so a once-a-week logger keeps 4 readings
  on log day; `bodyTrend` and the verdicts are unchanged.
- Pages as built, where they differ from the drawings: Done (or Upload) and Body's Check in are
  pinned under the card, not inside it; the review card sits above the exercises; marks read as on
  Home ("+1 rep"); group names are Progress's; Body has no "was falling" figure, only the existing
  rate, goal-date and verdict lines; RIR shows on the Exercise page and in Copy, not on Workout.
- A refused current workout gets Retry and Done and is discarded from its page after Done, as before.
- The Exercise chart leaves light days out, as the trend rules do; the list labels them.
- The verdict now says "keep an eye on your strength" (there are no exercises below), and a change
  under half a tenth reads 0, not -0.
- After the change review (2026-12-25): a falling flag hides the 12-week "hasn't moved" advice; a
  set missing its load (bodyweight aside) or its reps and time reads "not compared"; the review
  card gives no verdict beside the page's marks. Home's row weight stays unlabelled as drawn: it is
  the weight the logger starts on.
- Open for the owner: the review card compares matched sets and can say "steady" where the page's
  marks say up; a flat 4-week flag can sit beside "On track" from the 12-week verdict.

## Verification
Step 2: `scripts/check` passes; `HomeDraftRefreshTest` and `RestOverrideTest` pass on an emulator.
Home checked there against the drawings with synthetic rows, offline and wiped afterwards: every
card state, the check-in card (swipe, typing, save, midnight, reminder tap), Back and tap-again,
six boxes, a six-workout Sunday, and 130%, 150% and 200% text. No Maestro flow covers it yet
(step 4).

Step 3: `scripts/check` passes. Every page checked on an emulator against the drawings with invented
history, offline and wiped afterwards, also at 150% text; the logger link keeps unlogged reps. Not
tried there: a refused upload, Keep mine and Take theirs, TalkBack.

Step 4: all 19 flows pass on an emulator signed in as the synthetic account; `scripts/check` passes.
Most were also run with the emulator clock on a check-in morning (the card pushes Start down), two
on a Sunday. The `local-workout-review` flow is gone: its button is only in the `coachLab` build,
which the flows do not install. Not run: `scripts/e2e --final`, `scripts/witness` on a real model,
the coachLab harness (`scripts/coach-eval/app_lab.py`; its Home may now need a scroll).

Lead (2026-12-25): `scripts/check` passes; all 20 flows pass on the final app code; the change
review (`docs/reviews/push/2026-12-25-2f39a41.md`) and the review of its fixes
(`2026-12-25-21d5129.md`) are triaged. Home, the finished workout and Body looked at with synthetic data.

## Handoff
Built, reviewed and merged into `main`; not pushed. Exact next action: connect the phone and run
`scripts/install-phone` from the `home-dashboard` worktree, which holds the full-suite results
(a checkout without them refuses; `scripts/e2e --final` there takes about 30 minutes). Then
the worktree and its branch can go. README lost its screenshots of the removed screens; new ones
from the synthetic account are the owner's call. Before any push, `scripts/ai-privacy-review`
needs a Claude reviewer (the owner no longer wants pi; it has no other path).
