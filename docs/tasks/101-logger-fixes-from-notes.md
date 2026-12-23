# 101 — Two logger fixes

Status: done · starting commit `838f379` · 2026-12-23

Two small screen fixes the owner asked for. Adding exercises to the catalog is separate:
[094](094-acting-reviewer.md) step 3.

## Outcome

1. **Up next hides while the remaining exercises are shown.** In a started workout, tapping
   "Show remaining exercises" hides the whole UP NEXT block; hiding the list brings it back.
2. **"Last" is always one row.** Today, when last time's sets used different loads, the plan
   table shows one "Last" row per set. Show one row, sets in order in every column, on both
   screens that use the table (workout preview and exercise card).

## Rules for the "Last" row

- `previewLast` returns one `PreviewValues` or null (no sets), and both callers use that.
- Reps and RIR: as today for equal loads, joined with ", ".
- Load, same load and unit on all sets: as today ("25 kg", "12p", "bodyweight").
- Load, same unit, different loads, unit kg, lb or plates, none null: numbers joined, unit
  once at the end: "7, 7, 6p", "25, 25, 22.5 kg".
- Anything else (mixed units, a null load, bodyweight): each set's `previewLoad` joined with
  ", ", e.g. "25 kg, 25 lb, bodyweight".
- Never drop, merge or reorder sets: position n in each column is set n.
- On the test emulator at default font size, three sets such as "7, 7, 6p" and "25, 25, 22.5 kg"
  should each stay on one line. If they don't, adjust the column weights in `PreviewTableRow`
  (one set of weights for all rows, so columns stay aligned). Keep the stacked narrow layout.

## Where

- `android/app/src/main/java/com/repknot/app/ui/WorkoutScreen.kt`: preview table (about line
  184), `PreviewTableRow` (206), Up next block (270), exercise card table (451).
- `android/app/src/main/java/com/repknot/app/WorkoutPreviewText.kt`: `previewLast`.
- `android/app/src/test/java/com/repknot/app/WorkoutPreviewTextTest.kt`.
- New flow `e2e/remaining-exercises.yaml`, in the style of `e2e/edit-during-rest.yaml`.

## Out of scope (do not modify)

`docs/features.json` (the lead's), `docs/status.md`, `data`, `domain`, `supabase`, `scripts`,
the exercise picker, restyling the remaining list, any other screen, new dependencies.

## Acceptance

Each item needs evidence that fails on the starting commit.

- JVM tests for every load rule above. `mixedLoadsUseAlignedRows` asserts the old behavior the
  owner asked to change: replace it and say so under `Review:`.
- The new flow: start a workout, see "UP NEXT", tap "Show remaining exercises", assert "UP NEXT"
  is not visible, tap "Hide remaining exercises", assert it is back, discard the workout.
- Test-first, as AGENTS.md says for bug fixes: commit the failing tests and flow, then the fix.
- Checked on the emulator with a last session of mixed loads (synthetic account only).

## Verification

`scripts/check`; `scripts/e2e e2e/remaining-exercises.yaml e2e/workout-review.yaml
e2e/start-and-discard-workout.yaml`; after the last commit the full `scripts/e2e`; then
`scripts/init --stop`.

## Progress

- [x] Failing JVM tests and `e2e/remaining-exercises.yaml` (`852f5db`).
- [x] Up next hidden while the list is open; one "Last" row (`ae26233`).
- [x] Column weights widened for Load (`0e04afc`).
- [x] Checked on the emulator with a mixed-load last session; full e2e suite.

## Decisions and discoveries

- The new tests use `assertEquals` on the whole result, so they compile against the old list
  return and fail there. `mixedLoadsUseAlignedRows` is replaced, as the acceptance says.
- Different bodyweight loads list each set ("5 bodyweight, 10 bodyweight"), per the rules.
- At the old weights "25, 25, 22.5 kg" wrapped. Label, Reps, RIR, Load, Date are now 0.7,
  1.65, 0.9, 1.65, 1.1 (were 0.75, 1.8, 1.1, 1.25, 1.1).

## Verification

- Red, unfixed code: `WorkoutPreviewTextTest` 9 run, 6 failed (list returned instead of one
  row or null); the new flow failed at `"UP NEXT" is not visible`.
- `scripts/check` passed with the final code.
- Full `scripts/e2e` on `0e04afc`, clean: 12 of 12 passed.
- Emulator, synthetic account: preview and exercise card show three mixed loads on one line in
  both plates and kg.
- Not verified: font scales above default, the stacked narrow layout on screen, a real device.

## Handoff

Merged to `main`; the full suite's clean run covers it (no later `android/` or `e2e/` change).
Lead checked the diff and the screenshots. F047 is
proven. Left: F048 needs a flow that finishes a mixed-load workout and sees one "Last" row on the
preview and in the logger; and the owner's look on the phone. The synthetic
account has one more finished Pull workout from the screen check.
