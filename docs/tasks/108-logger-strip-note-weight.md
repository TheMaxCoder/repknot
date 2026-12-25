# 108 — Progress strip by sets, coach note on the logger, a changed weight carries on

Status: done · Starting commit: `7cc5173` · Branch: `main`

## Outcome
Three changes to the in-progress logger, chosen by the owner on 2026-12-25 from a review of tasks
105–107. Everything else on the screen stays as it is (the owner looked at re-spacing the plan row
and set table and kept the current layout).

1. The progress line cuts every exercise into its sets, not only the current one.
2. The first active coach note for the exercise shows directly under its name, up to two lines, on
   every set; a tap opens the exercise sheet, which has all of them. This replaces task 106's "coach
   notes stay out of the main screen".
3. A weight changed today is offered for the exercise's next set. Sets left as offered follow last
   time's pattern, so planned lighter or heavier sets stay. Reps and RIR are offered as before.

Visual reference (ignored by Git): `work/ui-exploration/logger-three-changes.html`; its note and
numbers are invented and its colours are samples.

## Scope
Out (do not modify): Room schema, DAOs, sync, notification and alarm code, the plan row and set
table layout, the controls, the button, the finished and conflict screens. No new dependency.

## Risks
| What could go wrong | Harm | Step | Check |
|---|---|---|---|
| The next set is offered the old weight after a change, or a planned lighter set is overwritten | wrong weight logged | 2 | `WorkoutStateTest`: change carries, the unit goes with it, untouched sets follow last time |
| The carried weight is lost when the app restarts | wrong weight logged | 2, 4 | `e2e/weight-carry.yaml`: change the weight, log, relaunch: still offered |
| A long note pushes the controls or button off the screen | cannot log | 4 | With a long coach note and font scale 1.5, open a workout: the note ends in two lines and the Log button is fully visible |
| The strip is unreadable with many exercises | cosmetic | 4 | Start a workout with five exercises: the line at the top shows five separate groups, each cut into its sets |
| Two finished groups look the same, so the open exercise is not marked | lost place | 4 | Log every set of the first two exercises and swipe between them: the taller group moves with the exercise on screen |

## Plan
- [x] Failing test for the carried weight (test-only commit)
- [x] Carry the weight; strip; note; flow; docs; feature entries (F063–F065)
- [x] Emulator checks, change review, full suite

## Decisions
- Nothing new is stored. The offer is worked out from the sets already saved: walking them in order,
  a set whose weight differs from what was offered for it becomes the offer for the rest. So a
  correction, Undo and a restart all give the same answer.

- The placeholder sets of one older `WorkoutStateTest` case now use the offered weight (30, not 1):
  under the new rule a placeholder weight reads as a change. Its assertions are unchanged.

## Verification
- `scripts/check`: passed.
- `scripts/e2e` with weight-carry, logger-swipe-exercise, logger-advance-undo, remaining-exercises,
  logged-set-survives-kill: 5/5.
- Emulator, synthetic account, offline with a temporary local note (removed afterwards): the note
  ends in two lines and opens in full; at font scale 1.5 the button stays in view; five grouped
  segments; a changed weight is offered for the next set.
- Not verified: TalkBack, a real published coach note, the phone.

## Handoff
- Done on `073515a`: change reviews `docs/reviews/push/2026-12-25-c167e32.md` (one finding fixed,
  one dismissed there) and `2026-12-25-3ed4b7c.md` (none); `scripts/e2e --final` 17 of 17.
- Installed on the owner's phone 2026-12-25, on their word. Next: push on their word.
- Owner, on the phone: the coach note with a real brief, and whether the strip reads well.
