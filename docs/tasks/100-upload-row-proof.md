# 100 — Prove Home's waiting-to-upload row and give a refused workout a way out

Status: ready · starting commit: record when started

From finding 2 of [the 2026-12-20 change review](../reviews/push/2026-12-20-e6ae4be.md) and
097's open evidence (F043, F044).

## Outcome

- The count behind Home's "waiting to upload" row is a pure function with a JVM test
  (finished, upload requested, local revision ahead of pushed, not the open session), and
  F044 gets that test as its check.
- F043 gets a check that fails if the push after Finish moves back inside the action lock
  (drive `WorkoutViewModel.finish()`/`done()`, not only `finishAndPush`).
- A workout the server refuses on every attempt (a 4xx other than auth, timeout or rate
  limit) has a way out of the row. Decide with the owner before building: show it as a
  conflict to resolve, or let the owner discard the local copy. Finished workouts are
  read-only since 095, so today the row never leaves.

## Plan

1. Extract the predicate, test it, set F044's check (new feature entry if wording changes).
2. View-model test for F043.
3. Ask the owner about the refused-workout exit; implement with an e2e flow if UI changes.

## Handoff

Next action: step 1.
