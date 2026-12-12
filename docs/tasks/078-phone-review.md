# 078 — Read-only local phone pilot

Status: done · Start: `3469de5` · [051](051-portable-coach.md) · [ADR 010](../decisions/010-portable-coach.md) · [ADR 012](../decisions/012-health-workspace.md)

Owner authorized a read-only pilot using workout history on the connected phone. Use only the signed-in device owner's local Room snapshot on demand in the regular debug build. Show evidence, no training edits, automatic suggestions, external provider, retained review, live mailbox, deployment to a backend or new sync. Existing app sync is independent; do not launch it on the owner phone. No personal rows, screenshots or account identifiers in logs or the repository.

Acceptance: offer a dated comparison on Home, guard account binding, suppress disputed or incomplete results, and allow closing without saving. Test eligibility and synthetic device flows. Install in place only if package, signing key and schema match and no workout is active. Leave owner review to the owner.

Plan: use the local review projection and existing evidence text, verify with fixtures and the offline emulator, then check the update on the connected device. Implemented F027. The debug-only dialog anchors the seven-day view to the latest nonfuture finish and uses the existing 28-day matching logic, including local offline finishes. No automatic training actions or new storage. Closing or leaving the foreground drops the displayed review.

Verified: `scripts/check --offline` passed including 11 CoachSnapshotTest cases. `python3 -B -m unittest discover -s scripts/coach-eval` passed 38. The first Maestro attempt exposed a signed-out synthetic AVD. The final `scripts/e2e --no-install` passed eight offline journeys against the explicitly installed build; the flow now checks the denial state or the dated review as appropriate. The `scripts/coach-eval/app_lab.py` harness also required and passed a signed-in matched comparison during an API outage and denial after sign-out. Inspected synthetic UI and supporting sets. `scripts/init --stop` stopped the emulator; containers removed.

Review: owner scope interpreted as a local read-only comparison, not production delivery. Added a binding check, not a new login path. The account-state flow change did not replace the signed-in assertion: both lab branches were exercised. Checked for an active workout, foreground app and pending uploads before an in-place `adb install -r` of the regular debug APK on the connected phone. Signing certificate and Room schema matched, no migration or data clearing. Verified the installed APK hash and SQLite quick check after update. Existing package-update broadcasts and normal sync are unchanged. Did not launch the owner UI or export personal records.

Handoff: owner to inspect Home → Review recent workouts and report whether the comparisons are useful. No live mailbox, provider, background automation or change to training plans. No owner UI verification claimed.
