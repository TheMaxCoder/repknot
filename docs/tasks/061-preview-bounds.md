# 061 — Validate session-only time adjustments

Status: done · starting commit `53f383cf6008da064681ccc3f7943d7b9cc065d4`

## Scope and acceptance

[051 M5](051-portable-coach.md) first bounded adjustment. Keep existing explicit
time selection, reason and Full undo. Validate options before exposing them.
No automatic or lasting changes. Synthetic dry runs must establish that local
plans pass and invalid ones are rejected independently, leaving the full workout.

## Delegated implementation

Only edit android/app PreviewDraft.kt and PreviewDraftTest.kt. Add validation
when attaching estimates to the exact originating draft in withEstimates.
Keep identity checks. Accept only limits 20, 30 and 45 with estimated minutes
1..limit, nonempty original and one count per row, positive original planned
sets, each count within 0..plannedSets, first count >= min(2, first plannedSets).
Filter each option independently. Copy accepted counts to prevent later mutation.
Keep the existing selection behavior and undo. No new adjustment inputs.
Test each guard with synthetic cases, mixed valid and invalid plans and mutation.
Include a dry run generating actual domain timePlan options for varied workouts
and all three budgets, verifying selection preserves load, unit, reps, effort,
identity and relative order, Full restores exact originals, and manual edits
retire options. Do not weaken existing tests. Run cd android && ./gradlew
:app:testDebugUnitTest --tests com.repknot.app.PreviewDraftTest if SDK available.
Lead reruns checks and reviews integration.

## Out of scope

No UI, data, model, network, program, sync or dependency changes. No device,
docs, features, commits or delegation. Do not read .env, private-data or
real records. Do not modify other worktrees.

## Verification and handoff

Built in an isolated worktree on the starting commit and integrated after
060 at `9efb75d`. Review the decision to use existing explicit budget
selection as the first bounded adjustment. Only local estimates enter this
path. The checks enforce a shape and count envelope, not the accuracy of a
duration forecast or authorization for remote actions. No new user action
or schema. The existing time-budget feature and flow still apply.

Seven focused PreviewDraftTest cases passed, including synthetic dry runs
with repeated exercises, every supported budget, invalid siblings, mutation,
Full undo and manual edits. The first isolated scripts/check was interrupted.
A clean rerun passed. Integrated replay passed 19 cases with
python3 -B -m unittest discover -s scripts/coach-eval.

Integrated scripts/check passed. scripts/e2e e2e/time-budget.yaml passed
in airplane mode on the working tree. Inspected a reduced preview, including
reason, limited timing warning and Start. Original synthetic records matched
afterward. Restored connectivity settings and stopped the emulator.
No owner phone, live delivery, automatic or strategic changes tested.
Next follow [051 M6](051-portable-coach.md) for contextual input.
