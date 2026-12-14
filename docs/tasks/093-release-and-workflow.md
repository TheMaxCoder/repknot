# 093 — Local integration, autonomous runs and ordinary-use handoff

Status: done (local preparation only). Start `b8832f7` ([091](091-five-follow-ups.md)); local main was `2d0d2be`. No new product behavior. No push, installation on the test phone, live checkout changes, external recovery or private workout inspection.

## Outcome and plan

- [x] Confirm the reviewed branch descends from main. Preserve the three unfinished 049 edits and the separate November report outside the release commits. The original status edit overlaps the release notes in patch context; a narrower patch applies cleanly.
- [x] Carry the two pilots' working agreement into the project entry point and reusable guide. Prove a fresh reader can decide when to proceed, pause and report. Keep the existing independent review, privacy and evidence gates.
- [x] Run the release checks on the candidate in a clean worktree, then review the uncovered range. Check ancestry, avoid truncated evidence, apply only reviewer verdicts and record limitations. Fast-forward local main only if the pending edits can be preserved. Leave the private automation in its current running checkout.
- [x] Hand off the next ordinary upload to [082](082-autonomous-coach.md). Real use, integration with a configured account, and publication are not acceptance criteria for this local preparation task.

## Decisions and discoveries

- The older shared checkout reported overdue weekly and change reviews. The reviewed tip has both reports and `scripts/review-due` is quiet there. Do not treat a retrospective review as proof of user benefit.
- The shared local configuration was found empty. A previous worker checkout linked it and used a sandbox mask. Timing does not establish how the file changed. Treat the earlier device evidence as offline only. Do not restore credentials, access backups or change a running service without approval. This candidate has no backend configuration and uses no links to shared local inputs.
- Keep the private publishing and correction fixes separate: updating the scheduled checkout would activate them. Distinguish the version that handled each real upload from the one tested locally.

## Verification and handoff

A fresh reader of the entry point rejected linked configuration, kept sync lead-owned, parked dependents awaiting review and continued approved documentation. It distinguished phone delivery from owner benefit. The unrelated parked 050 reminder does not grant permission to start it. The reusable guide, setup question, templates and lesson were updated separately. Its self-test and build passed. No new hook or supervisor.

At `58e770f`, `scripts/check --offline` passed build, lint and 212 JVM cases; `scripts/test-e2e-evidence` and `python3 -B -m unittest discover -s scripts/coach-eval` (39) passed. `ANDROID_SERIAL=emulator-5554 ./gradlew --offline :data:connectedDebugAndroidTest` passed 37 cases with three optional transport and shared-session integrations skipped. The app instrumentation from 091 was not repeated; product code is unchanged and that runner cleared the demo previously. `scripts/e2e` freshly installed the candidate and passed all ten unchanged journeys with the synthetic offline fixture. `scripts/init --stop` completed.

`scripts/change-review c0dc032` found no new issues; static only. `scripts/features apply` had no verdicts. `scripts/features validate` reported 18 of 36 approved. The 12 prior review ranges covered 85 commits once each; this review adds two more. The remaining triage is documentation only. `scripts/privacy-check --revs origin/main..HEAD` passed without a configured environment, so repeat it with restored local settings before requesting a push.

Local main fast-forwarded to the reviewed candidate. Verified the preserved edit lines and file checksums. No changes to the live coaching checkout. Next: obtain permission to recover just the missing configuration from backup, check the configured build privately and repeat release gates before asking to push. Keep phone installation and activation of the separate coaching fixes subject to their own approvals. Ordinary-use validation is still open.
