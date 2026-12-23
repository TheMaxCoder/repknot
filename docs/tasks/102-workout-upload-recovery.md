# 102 — Recover workouts when an upload conflicts or loses its reply

Status: ready · starting commit `e325c2f` · 2026-12-24

## Outcome and scope

After Finish and Done, Home or History gives the owner a way to resolve any conflict for that workout, including after restart. If the server saved the first upload and its reply was lost, retry acknowledges the existing copy when the saved server revision still matches. A real competing edit or deletion still requires a choice. Preserve offline Finish, Done during upload, and the legacy share and upload paths.

## Plan and progress

1. Reproduce the lost reply in a synthetic sync test. Reproduce a reply that conflicts after Done, including a server deletion. Commit the failing regressions first.
2. Make pending first uploads reach the existing receipt check. Prove a genuine competing edit is still preserved and that retry neither duplicates nor overwrites the workout.
3. Expose unresolved workouts outside the current logger and route Keep mine and Take theirs by workout ID. Verify that resolving an older workout leaves the current workout alone.

## Discoveries and verification

Findings 1–2 of the [weekly review](../reviews/2026-12-24.md) were confirmed by reading `SessionSync`, `SessionStore`, `WorkoutViewModel` and `AppNavigation`. The pending query only selects finished rows, whereas history refresh can mark a pending first upload conflicted before that query runs. Done clears the ID used by both resolution actions. The server receipt check already distinguishes a replay from a competing edit. No runtime reproduction yet.

## Handoff

Start with the synthetic regressions. Review sync and revision ordering against [sync and data §3–4](../decisions/sync-and-data.md). Run `scripts/check`, any affected Room checks and the touched emulator journeys before review.
