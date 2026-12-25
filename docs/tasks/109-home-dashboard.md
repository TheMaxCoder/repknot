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
  Saturday while days last. Tapping any box selects that workout for today.

### Home, top to bottom
1. Header: weekday, date and "n of m done", "past weeks" link; "Coach" button when a brief exists
   (accented while unseen); a quiet cloud-done mark only when nothing waits to upload and signed in.
2. Existing exception rows (conflict, refused, failed or waiting uploads), only when they apply.
3. Week strip.
4. Check-in card when due (reminder days, before noon, not yet logged), opened by the reminder or by
   the waist card's "Check in"; otherwise the waist card (tap: Body).
5. Strength card: "Holding" or "Slipping"; how many of today's lifts are ready to move up and which
   are slipping, or the dip alert's wording when there is one (tap: Strength).
6. One main card:
   - workout running: elapsed time, progress segments, current exercise and set, Resume;
   - finished but not Done: title, "See the workout";
   - a workout finished today: what went up or down, "See the workout", tomorrow's workout;
   - Sunday: rest day, week summed up, coach's weekly note when there is one, tomorrow's workout;
   - otherwise the selected workout: name, usual minutes (median of its last 4 runs), Reorder,
     one row per exercise (sets × reps, last top load, "go up" / "slipping" / "coach note" marks,
     tap: Exercise), and Start at the bottom.
   Tapping a box always shows that workout's card with Start, also on a done day or Sunday.
- Home fits one phone screen with a five-exercise workout; it scrolls only when it cannot.

### Editing before Start
- "Reorder" opens the existing editor on a draft of today's workout; closing it returns to Home,
  which shows the draft with "Reset". Start creates the session from exactly what Home shows.
  The draft is dropped when another workout is selected, the date changes, or the program version
  changes (the existing message shows, and a queued Start starts nothing).

### Waist flag
- From the last 4 weeks (at least 4 readings over 14+ days): rising above 0.1 cm a week "Up", within
  ±0.1 "Flat for N weeks" (N = longest trailing window of 4 to 12 weeks that is still not falling),
  else "Going down" with the long-trend goal date. Too little recent data falls back to the existing
  12-week verdict. "Too fast" and "Goal reached" keep priority. Trend, goal date and their 12-week
  method do not change.

### Check-in card
- Two dials, weight (0.1 kg) and waist (0.25 cm), start at the last readings, dimmed. A dimmed value
  is not saved: swipe it, or tap and confirm, to set it. Save stores only set values, dated today.
  "Other date or a note" opens the existing dialog.

### Pages
- Body: status, waist chart with goal, weight chart, check-ins (swipe to delete, with the existing
  confirmation), Check in.
- Strength: dip alert, search, lifts grouped Ready to move up, Slipping, Holding, Not trained
  recently, with a small trend line and last top set; every recorded exercise is findable.
- Exercise: status, best and last, "at <load> for N sessions since <date>", chart of the top
  weight over the last 12 sessions with that set's reps, sessions with one row per set, coach note.
- Past weeks: recorded workouts grouped by week; upload state only when not uploaded.
- Workout: one screen for a just-finished and a past workout: date, minutes, sets, upload state or
  conflict choice, Copy, notes, exercises with sets and last time; Done (or Upload) and the
  review card for the current one; refused-upload discard as today.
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
| A finished workout cannot be Done, uploaded or resolved from the new screen | stuck workout or lost upload | 2, 4 | `e2e/workout-review.yaml`; conflict and Upload branches kept from the current screen |
| Deleting a check-in by swipe skips the confirmation | data loss | 4 | `e2e/delete-synced-check-in.yaml` confirms the dialog |

## Plan
- [ ] 1. Domain rules with JVM tests: week plan, waist status, exercise trend
- [ ] 2. Home, navigation and the draft; remove preview, sheet, tabs, time budget
- [ ] 3. Body, Strength, Exercise, Past weeks, Workout pages; logger sheet link
- [ ] 4. Flows, feature list, decisions, architecture, code map
- [ ] Lead: checks, screens, change review, full suite, merge, install on the phone

## Decisions and discoveries
- The waist status the app had ("On track" / "Stalled") uses the 12-week trend only, so a flat
  month after a steady fall still reads "On track". The 4-week flag is added beside it.
- `todaysWorkout` stays: data tests use it to prove history rotation across sync.

## Verification
(to fill in)

## Handoff
Exact next action: independent review of this plan, then step 1.
