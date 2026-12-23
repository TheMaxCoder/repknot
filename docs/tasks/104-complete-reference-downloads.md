# 104 — Keep the program cache when a download is incomplete

Status: ready · starting commit `e325c2f` · 2026-12-24

## Outcome and scope

Refresh replaces exercises and programs only after the phone has received the complete snapshot, including program workouts and prescriptions. An interrupted or capped read keeps the last good cache and its active program. Follow [sync and data §2](../decisions/sync-and-data.md).

## Plan and progress

1. Add a synthetic regression that seeds the cache and simulates a capped response for top-level rows and nested children. Confirm the old cache is replaced on the unfixed code and commit the failing regression first.
2. Reuse the complete-read checks from workout history where they fit. Page in a stable order, validate nested counts and replace in the existing Room transaction only after the checks pass.
3. Verify that a complete refresh can still add and remove reference rows and that a capped response leaves the prior active program usable.

## Discovery, verification and handoff

Finding 4 of the [weekly review](../reviews/2026-12-24.md) was confirmed by reading `ReferenceSync`, `ReferenceStore` and the configured row cap. The unpaged reads predate the reviewed range. No hosted failure or cache loss was observed. Start with the capped-response fixture, then run `scripts/check` and the relevant Room checks.
