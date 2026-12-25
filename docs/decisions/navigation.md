# Decisions: navigation and history screens

Status: current · Updated: 2026-12-25

What holds now for how the app is navigated and how recorded history is shown, with the
reasons. How it is built: [architecture](../architecture.md). Change a decision here in the
same commit as the code; the commit message says what changed and why.

## 1. No tabs: Home is the root of one back stack (task 109)

**Decision.** There is no bottom bar. Home says what to do today and what is stalled; every other
page opens from what it is about (waist card to Body, strength card to Strength, an exercise row
to Exercise, the date to Past weeks) and pushes on one saveable back stack. System Back pops it;
screens have no visible Back buttons. Settings opens from Home only. A page opened from the logger
pops back to the logger. A small app navigation state model, no navigation library. Routing state
stays separate from the current workout's ID and upload state.

**Why.** The owner approved this design on 2026-12-25: one Home for what to do today and what is
stalled, with the other pages reached from what they are about.

**Rejected.** Three tabs with their own stacks (the earlier decision); a navigation library before
deep links or richer flows need one. A separate preview screen and an Other workouts sheet: the
week boxes select a workout on Home.

**Consequences.** A new page needs a card or row to open it from. Navigation changes need focused
JVM tests.

**Revisit when** app links, deep links or a page with no natural place to open it from are needed.

## 2. The logger takes the whole screen (ADR 004; task 095)

**Decision.** The workout logger takes the screen for a newly loaded workout; a finished, current
one shows the Workout page there. Leaving an in-progress workout keeps the draft and its unsaved
input; Home offers to resume it, and offers no other Start while a workout is current.

The in-progress logger is one screen with no menu or footer (task 106): the exercise name opens
that exercise's sheet (sets, rest target, coach notes, exercise and session notes, swap, past
sessions), and the exercise list pulls down from the progress line at the top (every exercise,
editor, Finish, Light day, Discard). A sideways swipe on the name and table changes exercise;
nothing swipeable sits near the bottom edge. A finished exercise stays up until the rest target or
a tap, with Undo. The Log button is the rest timer, stays available during rest, and there is no
Ready step. The first active coach note for the exercise sits under its name, up to two lines, and
opens the sheet (task 108): advice that has to be looked for is not seen while training.

**Why.** Logging is a focused task; global navigation inside it invites mis-taps. Between sets
the owner reads the last and current numbers, and after the chime lifts without touching the
phone, so those stay visible without scrolling and nothing has to be tapped to get ready.

**Rejected.** The logger as one more destination. The scrolling exercise card with a ⋯ menu, a
permanent remaining-exercises list and a footer. A Ready step or a rest-locked Log button. From
task 105: the full-screen rest wave, a workout sheet opened from a line at the bottom, chevrons on
the controls, keeping coach notes off the logger (task 106), and advancing as soon as the last set
is logged, which hid the comparison just earned.

**Consequences.** Home is the way back into a workout.

**Revisit when** a second simultaneous workout or a watch client is considered.

## 3. A finished workout is read only, on one screen (task 109)

**Decision.** The workout just finished and any past one open the same Workout page. It shows sets,
last time's and notes, and edits none of them: no set or note editing and no Light day switch. The
current finished one adds Upload or Retry, Done and the review card, and has no Copy; any other
adds Copy workout. A conflict offers Keep mine and Take theirs and a refused upload can lose its
phone copy, as before. Every action takes the shown workout's id.

**Why.** The owner never edits a finished workout or its notes (2026-12-25).

**Rejected.** Keeping note editing and the Light day switch behind a menu on the finished screen;
Copy on the current finished workout (the owner removed it).

**Consequences.** A mistake noticed after Finish cannot be corrected in the app.

**Revisit when** editing recorded workouts is wanted.

## 4. Past pages cover everything recorded (ADR 004; task 109)

**Decision.** Past weeks, Workout and Exercise read Room snapshots: finished, pushed and
conflicted workouts, including phone-only, light and empty ones, but not active drafts. Browsing
never requests an upload or edits a session. Exercise lists every recorded session of the
exercise, in all units, including mixed or missing ones; its status, best and chart use
comparable exposures only. Every recorded exercise is findable from Strength, also those Progress
cannot judge.

**Why.** Progress's comparable lineage omits unknown units and earlier variations; showing only it
would hide recorded information.

**Rejected.** Computed exposures as the archive.

**Consequences.** Editing records and search beyond exercise names are separate future requests.

**Revisit when** past workouts need searching or editing.

## History

Replaces ADR 004 (app navigation and history), including its 2026-11-02 presentation
follow-up. Original text: `git show ecf5870:docs/decisions/004-app-navigation-and-history.md`.
Task 109 replaced the three tabs and the History screen's two lists.
