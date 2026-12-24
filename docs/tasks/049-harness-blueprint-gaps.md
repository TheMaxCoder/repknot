# 049 — Harness: close the blueprint gaps

Status: in progress · starting commit `9e497b9`

## Outcome
The agent harness is moved step by step toward the published harness-engineering pattern
(Fowler/Böckeler "Harness engineering for coding agent users"; OpenAI "Harness engineering";
Anthropic "Effective harnesses for long-running agents" and "Harness design for long-running
application development"). Repknot already has the map, task memory, roles and AI reviewers;
the thin middle is a one-command boot, end-to-end checks, a machine-readable feature list and
checks on the docs themselves. One gap at a time; each closed gap gets a steering-log entry
(`docs/harness/steering-log.md`).

## Scope
- Lead-built (owner preference 2026-11-30), not delegated.
- Map, don't rename: `docs/tasks/` stays the execution plans, `docs/decisions/` the ADRs.
- No CI and no new blocking hooks (AGENTS.md); new checks go into `scripts/check` or print hints.
- Out of scope: app behavior changes.
- Every step ends with: AGENTS.md updated (command + when to use it), this checklist and the
  handoff's next action, the `docs/status.md` line, a steering-log entry, and a fresh-agent
  check (an agent with no chat history, read-only, answers from the repo how to use the step).

## Plan / progress
1. [x] `scripts/init` — boot or reuse the test emulator, install, launch, confirm alive; `--stop`.
   AGENTS.md "Device checks" says when to boot (not per change; once per push batch for UI work).
2. [x] Maestro 2.13.0 + 3 flows in `e2e/` (start and discard a workout; a logged set survives
   force-stop; History opens a workout) and `scripts/e2e`, which records pass/fail per flow with
   the commit and a dirty flag in the ignored `.check-results/` (renamed from `.e2e-results/` in step 3).
3. [x] `docs/features.json` (17 entries: 3 Maestro, 10 unit-test checks, 4 without a check yet) +
   [ADR 009](../decisions/review-and-evidence.md); `scripts/features` (status, validate, evidence,
   apply); `scripts/check` runs validate and records its result; `scripts/change-review` attaches
   the evidence and asks for "Feature verdicts". Only the reviewer flips `passes`.
4. [x] `scripts/check-docs` inside `scripts/check` (task statuses, links, passing features have a
   check file and an approving report); then slim `docs/status.md` back to a routing page.
5. [x] Module-rule check with FIX messages: `scripts/check-ui-storage` in `scripts/check` keeps DAOs,
   the database and Room out of `app/ui/`. A script, so no detekt or Konsist dependency.
6. [ ] Steering log and AGENTS.md. Done 2026-12-24: [verification](../harness/verification.md) (which check
   proves what, risk tables, who may change a rule), `Prevent:` lines, `scripts/witness`, the emulator lock.
   Left: trim AGENTS.md toward ~100 lines (193 now).
7. [ ] Scorecard from git, the miss log and review reports (first-attempt pass rate, review rounds).

## Decisions and discoveries
- Cold boot ~30 s vs snapshot boot ~6 s (measured 2026-11-30). Cold boot chosen: state persists
  like a real phone; a snapshot is ~3 GB and rolls back the app's data. Loading then deleting a
  probe snapshot left the app's data without its APK; `scripts/init` reinstalled and the
  synthetic account was intact. Revisit a fixed snapshot only if Maestro needs a fixed start state.
- Emulator paths live in `.env` (`REPKNOT_AVD_HOME`, optional `REPKNOT_AVD`,
  `REPKNOT_EMULATOR_SERIAL`); the script only ever addresses the emulator serial.

- Maestro: installed with mise (`maestro@cli-2.13.0`), outside the repo; not a Gradle
  dependency. Its analytics are opted out with `MAESTRO_CLI_NO_ANALYTICS=1` in `scripts/e2e`.
- Flows never `clearState` (it would sign test2 out) and avoid the account's numbers; they match
  labels and patterns. `common/start-at-home.yaml` discards a workout left by an earlier run.
  A check-in flow was dropped: saving one uploads to the dev backend at once, so each run would
  add rows to the synthetic account. Flows never tap Upload for the same reason.

- Evidence is valid for HEAD when android/ and e2e/ are unchanged since the run's commit (a
  docs-only commit does not invalidate it). `scripts/check` runs with args other than `--offline`
  are partial and not evidence.
- Append-only is enforced against the pushed base (merge-base with origin/main), so edits before
  the first push are not caught; `FEATURES_BASE=<rev>` overrides the base for tests.
- Each step now ends with a fresh-agent check: an agent with no chat history answers, from the
  repo alone, how to use what the step added.
- Step 5 covers screen files only. Four ViewModels take DAOs directly although the architecture
  notes say repositories separate UI from storage; whether to change that is a separate decision.
- `scripts/check` also records `seconds` per run. No slowdown warning until there are comparable runs.

- Witness model (2026-12-24): Haiku 5.5 got 16 of 16 verdicts right on eight checks, half of them on a
  build with planted bugs, for under a cent and under three minutes per run. GPT-6 Luna raised one false alarm on the
  good build; its run on the broken build is still to be repeated. Haiku is the default.
- Small review fixes no longer need a second full suite before a push (owner decision, 2026-12-24).
- After about three tasks: are findings caught at lower steps than before? If not, drop the risk tables.

## Verification
- Step 5 (2026-12-23): `scripts/test-ui-storage` ok; `scripts/check --offline` passed; a DAO import
  in a scratch clone's `HistoryScreen.kt` failed the check; replay in the steering log.
  A fresh read-only agent answered from the repo what the rule covers, which command shows it and
  where run times are.
- Step 1 (2026-11-30): reuse path → READY, Home showed the synthetic account; cold boot via the
  script → booted in 27 s; `--stop` twice (stops, then "not running"); missing AVD and
  `--no-install` without the app → FAILED with a FIX line; unknown flag → usage, exit 2.

- Step 2 (2026-11-30): `scripts/e2e` → 3/3 PASS (~80 s for the suite, plus install); a copy of
  a flow with a wrong assertion → FAIL recorded, exit 1; a workout left open before a run was
  discarded by the start flow and the flow passed; unknown option / missing flow → FAILED + FIX.

## Handoff
Step 4 done 2026-12-20: `scripts/check-docs` runs in `scripts/check` (links resolve, task statuses,
status page at most 60 lines linking every open task and no done-and-pushed one, no orphaned docs);
`scripts/tidy` removes finished files once pushed and `scripts/review-due` says when; status.md is
a 37-line routing page. Verified: `scripts/check --offline` passed; check-docs failure cases tested
in a throwaway worktree (no status, 107 lines, unlinked open task, broken link, link inside inline
code ignored, done-and-pushed link, orphan); `TIDY_BASE=HEAD scripts/review-due` printed the tidy
reminder; a fresh read-only agent answered from the repo when files leave, how to read one back,
and what status.md holds. The check does not catch a status line naming a finished step inside an
open task (the step-3 finding); that needs judgment, not a rule.
Step 5 done 2026-12-23 (`scripts/check-ui-storage`).
Next action: rest of step 6 (shorter AGENTS.md); try a device-free screen test on the logger after task 107. Confirm step 1's steering entry fires: a fresh session uses
`scripts/init` unprompted for a UI check.
Open from the change review of 107 (`docs/reviews/push/2026-12-24-cf02864.md`, finding 2): `scripts/init` run alone
tests the emulator lock and lets it go before it installs, so its build can land in the middle of another
session's `scripts/e2e`, which then credits the wrong commit. Hold the lock until init exits, with a stub test in the
style of `scripts/test-witness`.
