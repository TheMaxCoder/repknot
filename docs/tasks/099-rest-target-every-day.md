# 099 — A changed rest target applies on every day and stays

Status: in progress · starting commit `b0325cc` · 2026-12-20

## Outcome

The owner taps an exercise's rest target (2:00 ↔ 3:00) once and it holds for that exercise
on every day: days where the program plans it with another rest and days where it is
unplanned. The program wins again only when the program itself changes that exercise's
rest. Owner decision 2026-12-20 (this replaces "lasts only on days with the same program
rest", F029's narrower reading).

## Bug (reproduced)

In a workout, the owner changed the target of an exercise that was unplanned that day but
planned with 3:00 on another day. The changed target applied to the current rest only; the
next sets fell back to 2:00. Cause: `AppSettings.retireChangedTargets` runs whenever the
active program row is observed and treats any saved target whose program rest is not in the
plan as stale, including targets saved on unplanned days (`@none`), so a reload during the
workout cleared it. Separately, `restTargetS` only looked up the target saved against the
same program rest, so a target never crossed between planned and unplanned days.

## Plan

1. Regression tests, committed red: `WorkoutTimingTest.aSavedRestTargetAppliesOnEveryDayOfThatExercise`
   (unit) and `RestOverrideTest.aTargetChosenWithoutAPlanSurvivesAProgramReload` (emulator).
2. Fix: lookup uses the exercise's one saved target whatever the day's program rest; retiring
   never touches a target saved on an unplanned day, and still retires one saved against a
   program rest the plan no longer uses.
3. `scripts/check`, the rest e2e flows, architecture note, feature entry, install on phone.

## Progress

- Step 1: both tests fail on `b0325cc` for the expected reason (unit: 120 instead of 180;
  emulator: 120 instead of 150 after a program reload). Test-only commit `21f6aec`.
- Step 2: fix committed; both tests green, `scripts/check` passes. One existing unit
  assertion changed on purpose: a target saved against 3:00 now also applies on a day the
  program says 2:30 (the old "stays on its own program rest" reading); retiring on a program
  change is still covered by `RestOverrideTest.programChangeRetiresTheOverrideEvenWithoutAnotherTap`.

- Change review (2026-12-20, finding 3): tapping back to the day's program rest now clears
  the saved target instead of pinning that value on other days (test-first, `05990f3`).

## Verification

Red: `./gradlew :app:testDebugUnitTest --tests com.repknot.app.WorkoutTimingTest` and
`ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.repknot.app.RestOverrideTest`.

## Handoff

`scripts/e2e` passed all 11 flows on `f13f5eb` (the emulator had lost the test2 sign-in after the
connected test run; signed back in first). Installed on the owner's phone
(2026-12-20, `68d7438`). Next action: `scripts/change-review` with the unpushed batch.
F045 evidence (2026-12-20): the tap, keep, clear and retire rules are now pure functions
(`restOverridesAfterTap`, `staleRestOverrides` in `WorkoutTiming.kt`) that `AppSettings` only persists;
`WorkoutTimingTest` (F045's recorded check) covers the whole behaviour. Next action: reviewer verdict on F045.
Owner check pending: a tapped target holds for the rest of the workout and on another day.
