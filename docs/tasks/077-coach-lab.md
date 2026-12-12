# 077 — Isolated Repknot app integration

Status: done · Start: `3d97b9a` · [051](051-portable-coach.md) M4 · [ADR 011](../decisions/011-coach-delivery.md)

Scope: owner requested app integration after 076. Use a distinct emulator-only app ID and build type, no linked credentials, transient loopback endpoint only, disposable accounts and synthetic exercises. No hosted access, production endpoint, real data, automation or publication. The normal app must remain unwired.

Acceptance: show one locally reproduced observation on Home after normal authenticated history sync. Survive restart offline, dismiss durably, clear on sign-out. No coaching dependency on the upload path. Verify with the actual isolated app and local Auth/API, inspect the screen and check ordinary journeys offline.

Plan: build a lab-only gateway and build boundary, then wire receiver lifecycle and a read-only Home card. Exercise with disposable emulator and rerun checks.

Implemented `coachLab` with an isolated package, blank endpoint unless built for the emulator harness, disposable signup and no manual login form. The ordinary account binding and authenticated session refresh supply Room history. The separate receiver observes Room and account changes, rechecks evidence after the fetch, expires the UTC fixture, persists dismissal, and revokes on sign-out. The card uses existing local evidence labels. Feature F026 is lab only; its Python UI journey is not an evidence format supported by `scripts/features`, so the reviewer flag stays false.

Verification: `python3 -B scripts/coach-eval/app_lab.py` passed both branches on the read-only synthetic AVD. Inspected Home with the comparison, after dismissal, and after sign-out. Reopened with HTTP 503, dismissed, reconnected and restarted. In a fresh installation signed out while visible; both branches verified server session removal and signed-out restart. A first fixture attempt was denied direct program inserts as intended; the final fixture uses `publish_program` in disposable PostgreSQL without changing grants. Verified ordinary Home had no demo controls. Inspected APKs: distinct IDs, no linked URL or publishable key in lab DEX, no lab controller or lab network XML in debug.

`scripts/check --offline`, `python3 -B -m unittest discover -s scripts/coach-eval` (38), `scripts/e2e` (seven ordinary journeys in airplane mode) passed. After caching missing release dependencies and making the lab network domain explicit, `cd android && ./gradlew --offline :app:lintCoachLab :data:lintCoachLab :app:compileReleaseKotlin` passed. Repeated the app lab successfully. Restored airplane mode and ran `scripts/init --stop`; no test package or container left.

Review: lab-only auth, in-memory gateway, test HTTP policy and private loopback listeners. Fixed synthetic ticket and owner-scoped revision checks are not a production consent protocol. The harness installs/removes only its own new package and disposes the test database; ordinary app was stopped during online runs. No new live grants, provider or production sync changes. Not verified: physical device, real accounts, TLS, hosted gateway, or production logging with a connected mailbox. Handoff: [051](051-portable-coach.md) remains gated before real use. No further lab changes pending.
