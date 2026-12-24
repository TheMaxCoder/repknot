# Decisions: navigation and history screens

Status: current · Updated: 2026-12-24

What holds now for how the app is navigated and how recorded history is shown, with the
reasons. How it is built: [architecture](../architecture.md). Change a decision here in the
same commit as the code; the commit message says what changed and why.

## 1. Three tabs with their own stacks (ADR 004)

**Decision.** Home, History and Progress are bottom destinations, each with its own saveable
detail stack and view state. Back pops the current stack; at a non-Home root it returns to
Home; reselecting the current tab returns to its root. Settings opens as a detail of the tab it
was opened from (Home has it in its header). Screens have no visible Back buttons; system Back does it. A small app
navigation state model, no navigation library. Routing state stays separate from the current
workout's ID and upload state.

**Why.** A single global screen string lost the origin and per-tab state; three tabs cover
the app without a fourth destination for occasional Settings.

**Rejected.** Four or five bottom destinations; a navigation library before deep links or
richer flows need one.

**Consequences.** Navigation transitions need focused JVM tests; UI state must survive tab
switches and configuration changes.

**Revisit when** app links, deep links or more complex flows are needed.

## 2. The logger sits outside the tabs (ADR 004; task 095)

**Decision.** The workout logger and its finished screen hide the bottom bar. Leaving an
in-progress workout keeps the draft and its unsaved input; Home offers to resume it. A
finished workout's screen offers only Done once its upload is requested (or Upload for a
legacy unrequested one).

The in-progress logger is one screen with no menu or footer (task 105): the exercise name opens
that exercise's sheet (sets, rest target, notes, swap), the workout line at the bottom opens the
workout's sheet (exercise list, editor, Light day, Discard, Finish) and a swipe on it changes
exercise. A finished exercise advances to the next unfinished one, with Undo. Log stays
available during rest, and there is no Ready step.

**Why.** Logging is a focused task; global navigation inside it invites mis-taps. Between sets
the owner reads the last and current numbers, and after the chime lifts without touching the
phone, so those stay visible without scrolling and nothing has to be tapped to get ready.

**Rejected.** Logger as a fourth tab. The scrolling exercise card with a ⋯ menu, Up next, a
remaining-exercises list and a footer. A Ready step or a rest-locked Log button.

**Consequences.** Home is the way back into a workout.

**Revisit when** a second simultaneous workout or a watch client is considered.

## 3. History is a read-only archive of everything recorded (ADR 004)

**Decision.** History reads Room snapshots: finished, pushed and conflicted workouts,
including phone-only, light and empty ones, but not active drafts. It never requests an
upload or edits a session. The exercise directory groups recorded sets by exercise ID and
shows full history, including mixed or missing units, with compact per-session rows; full
notes and sets are in the linked workout detail. Exercise history is shared between
Progress, workout detail and the directory.

**Why.** Progress's comparable lineage omits unknown units and earlier variations; reusing
it as the archive would hide recorded information.

**Rejected.** Progress's computed exposures as the archive.

**Consequences.** Editing records, new sync actions and search filters in History are
separate future requests.

**Revisit when** editing recorded workouts from History is wanted.

## History

Replaces ADR 004 (app navigation and history), including its 2026-11-02 presentation
follow-up. Original text: `git show ecf5870:docs/decisions/004-app-navigation-and-history.md`.
