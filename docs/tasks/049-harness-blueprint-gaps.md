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

## Plan / progress
1. [x] `scripts/init` — boot or reuse the test emulator, install, launch, confirm alive; `--stop`.
   AGENTS.md "Device checks" says when to boot (not per change; once per push batch for UI work).
2. [x] Maestro 2.13.0 + 3 flows in `e2e/` (start and discard a workout; a logged set survives
   force-stop; History opens a workout) and `scripts/e2e`, which records pass/fail per flow with
   the commit and a dirty flag in the ignored `.e2e-results/`.
3. [ ] `docs/features.json` + ADR 009: about 15 core journeys from the PRD, each with one check
   (Maestro flow or named unit test), `passes`, `verified_at`, `verified_by`, `owner_check`.
   Lead adds entries; worker never edits; only the reviewer flips `passes`: `change-review`
   reports "Feature verdicts", the lead's triage commit applies exactly those.
4. [ ] `scripts/check-docs` inside `scripts/check` (task statuses, links, passing features have a
   check file and an approving report); then slim `docs/status.md` back to a routing page.
5. [ ] Module-rule check with FIX messages (detekt ForbiddenImport or Konsist): e.g. UI must not
   import Room DAOs. New dependency: flag under Review.
6. [ ] Widen the steering log beyond the worker miss log; trim AGENTS.md toward ~100 lines.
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

## Verification
- Step 1 (2026-11-30): reuse path → READY, Home showed the synthetic account; cold boot via the
  script → booted in 27 s; `--stop` twice (stops, then "not running"); missing AVD and
  `--no-install` without the app → FAILED with a FIX line; unknown flag → usage, exit 2.

- Step 2 (2026-11-30): `scripts/e2e` → 3/3 PASS (~80 s for the suite, plus install); a copy of
  a flow with a wrong assertion → FAIL recorded, exit 1; a workout left open before a run was
  discarded by the start flow and the flow passed; unknown option / missing flow → FAILED + FIX.

## Handoff
Next action: step 3 (`docs/features.json` + ADR 009, reviewer-only flips). Confirm step 1's steering entry fires: a fresh session uses
`scripts/init` unprompted for a UI check.
