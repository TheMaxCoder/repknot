# 090 — Review the 67 commits and prepare a release decision

Status: done. Starting commit `2d0d2be`; base `6176231`. [091](091-five-follow-ups.md) addressed the five open findings below in isolated branches; the original decision and evidence follow.

**Hold.** Next: reproduce a capped history response with synthetic data and prove cache replacement is safe before release. Also resolve [048](048-check-in-delete-intent.md) separately. No actual loss was established.

Outcome: give a push or hold recommendation with evidence and outstanding decisions. A review alone cannot prove the coach useful. No new features, publication, live changes, phone, or private history. Work separately from unfinished 049 edits. Limit two hours including a reporting reserve.

## Plan and progress

- [x] Check the range: November report covers five; eight further ranges cover 62 with no overlap. All fit the review limit.
- [x] Trace November findings at `99f898f` and the starting commit. Replacement keeps the row id, the logger restores state under that id, and saved input lacks an exercise identity check. The test wrapper records a clean HEAD even for a skipped install; evidence accepts it. Both need regression checks before fixes.
- [x] Reviewed deployed changes first, then the remaining ranges and weekly drift. The weekly overview truncated its combined diff; the eight follow-up range reviews did not. Static findings are not demonstrations of live behavior.
- [x] Reproduce and fix clear in-batch bugs locally. Kept red and green checkpoints separate. External and pre-existing risks are parked below.
- [x] Run final build, emulator journeys, database checks, independent review and evidence reconciliation. Record what remains unproven.
- [ ] Separate follow-up after this pilot: adopt the proven parts of the working agreement here and in the reusable harness. No harness changes in this run.

## Verification and handoff

Range map verified with `git rev-list` and `git diff --no-color -U8`. Ran `scripts/change-review` at eight exact endpoints and `scripts/weekly-review` at the starting commit in isolation. Separate preliminary reports; November verdicts are stale and must not be applied. `bdbe129` already addresses both stale cue findings. Baseline `scripts/check --offline`, isolated `python3 -B scripts/coach-eval/database.py` (4), Python discovery (38), Deno session/handoff tests (5 after granting temporary test directory access) passed. No hosted or private tests.

Weekly 4: existing preview test failed assembly before `c71aff2`; now compiles on every check and passed on the offline emulator. November 2 / weekly 5: `821cc05` reproduced the false evidence; after the fix `scripts/test-e2e-evidence` passed and the actual diagnostic start/discard flow did not count. Emulator launched manually with host graphics because the checked-in cold boot option is obsolete.

## Open scope and acceptance

- Private follow-ups (079/080): race a manual note against automatic publication; require conditional publication or reassessment. Reverse the commit order of two corrections to different existing sessions; require the second correction to trigger a new check even with unchanged count and maximum timestamp. Verify against the scheduled checker (ADR 016), not the superseded listener. These are documented risks, not confirmed private implementation findings.
- Weekly 1: pre-existing unpaged history cache replacement (SessionSync and SessionStore). Require a capped snapshot including nested sets to preserve local data, reject incomplete downloads and prove complete paging before cache deletion. Treat as a release concern; do not redesign sync during triage.
- Weekly 2: existing task 048, not a regression in this batch. Use the next free schema version, not 11. Weekly 6: move account and local file policy out of the review and quick-input screens in a separate refactor; retain denial and offline round-trip coverage.
- Remaining private verification is not authorization to access the private workspace. Keep the coaching pilot and unfinished tooling work separate. Do not publish.

## Fix checkpoints

- `d2bcd9f` excludes non-installs and old device records. `e41b34e` failed both draft flows; `cf471bc` passed both unchanged. Inspected the edit screen after a timer change.
- `20323a5` failed exactly three comparison cases, `630d5ba` passed them. Both review flows passed. Inspected Finish details and signed-out Home denial; no authenticated comparison on the offline emulator. Only conflict display changed, not sync.
- `25bedf8` failed two preference round trips, `dc769d4` passed all three app instrumented tests plus the current-rest flow. Retire settings when the active plan no longer includes that target for the exercise. Keep settings for still-valid rest variants. Unobserved intermediate programs cannot be inferred.
- `f8defa8` failed the adapter portability fixture; `7ac8fd6` passed all 39 Python checks. No live provider. `270d0d0` aligns cold boot with the supported host renderer: checked the argument against `emulator -help-gpu` before and after, then verified `scripts/init` cold boot and actual host rendering. The unsupported renderer was not launched.
- `scripts/check --offline` passed on each green checkpoint. The lead replayed the unchanged regression groups separately at all five red/fix pairs in a detached checkout; all failed for the intended reasons before and passed after. The independent reviewer was read-only and did not run those tests.

## Final evidence at `270d0d0`

- `scripts/check`: build, lint and 209 unit tests passed. `scripts/init` then `ANDROID_SERIAL=emulator-5554 ./gradlew :data:connectedDebugAndroidTest`: 31 passed including migration checks; three opt-in transport/shared-session integrations skipped without their fixtures or credentials. App instrumentation passed all three. `scripts/e2e`: 10/10 freshly installed flows passed, synthetic and offline. Restored the final build after regression replays; `scripts/init --stop` stopped the emulator.
- `scripts/test-e2e-evidence` and `python3 -B scripts/coach-eval/transport.py` passed. Transport used isolated services, not hosted credentials. `scripts/privacy-check --revs origin/main..HEAD` passed; no push gate or publication attempted.
- `scripts/change-review 2d0d2be` found no new issues in the 12 repair commits. `scripts/features apply docs/reviews/push/2026-12-14-270d0d0.md` applied 19 fresh verdicts; `scripts/features validate` passed. Seven entries lack a supported check and eight have passing checks but no positive verdict. Test results are not real-use proof.
- The ten report ranges cover 79 commits exactly once, including the five reviewed in November. The initial and [weekly](../reviews/2026-12-14.md) reviews reported 18 findings, 16 distinct: nine repaired here, two fixed by later original commits, five follow-ups above. No combined full-range verdict is claimed. Re-run the release checks and review any further changes before a push request.

## Pilot handoff

No owner intervention, avoidable stops or paid fallback. One retry for missing temporary test-directory permissions; no need for a supervisor demonstrated by a single run. The owner-facing board distinguished planned, in progress and proven work. Keep the up-front questions, bounded objective, visible checkpoints, independent reviews, time reserve and a single decision report as candidates for the follow-up. The review and repair branch is `cleanup-090`. The shared checkout, its untracked November report and unfinished 049 work were deliberately not changed.
