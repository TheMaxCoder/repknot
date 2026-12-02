# Repknot

Native Kotlin/Compose workout logger. Read `Repknot-PRD.md` for product scope,
`docs/architecture.md` for boundaries, and `README.md` for setup.

## Start and resume
- Read `docs/status.md` on entry and run `scripts/review-due`; mention anything it reports.
  Follow the user's current request first.
- For “continue,” resume its linked current task; otherwise take the next ready
  item within the agreed scope. Backlog ideas are not blanket authorization.
- Read the relevant task, architecture notes, and linked decisions, then inspect
  actual files and Git status/diff when available. Notes can be stale; reconcile
  them with evidence. Do not overwrite unrelated or unfinished work.
- A new request may interrupt a task: preserve its handoff instead of erasing it.
- Use one implementation task at a time per working tree (parallel work uses separate
  Git worktrees). No orchestration framework is required.

## Size the work yourself
- Small, clear, locally verifiable change: implement directly; no task file.
- Dependent steps, meaningful uncertainty, or likely handoff: create or update
  `docs/tasks/NNN-short-name.md` with an execution plan and progress.
- Consequential architecture choice that future work depends on: record a short
  ADR in `docs/decisions/NNN-short-name.md` when decided. This is independent of
  task size. Routine implementation details do not need ADRs.
- Upgrade a small task to a plan if investigation warrants it. State the choice
  briefly and proceed; classification and planning do not require approval.
- A task file contains: status, starting commit, outcome/acceptance, scope, plan/progress,
  decisions/discoveries, verification, and handoff. Keep enough context to resume
  without chat history; link stable repo docs instead of copying them.
- An ADR contains: status/date, context, decision, alternatives, consequences.
  Record accepted choices, not an approval ceremony. If superseded, link the new
  decision rather than silently rewriting the original rationale.

## Checkpoint and finish
- Update task notes after meaningful milestones, discoveries, and before stopping
  or handing off. Record the exact next action, blockers, unfinished changes, and
  commands/results actually verified. Do not wait until context is exhausted.
- Use task statuses: ready, in progress, blocked, done. Keep the blocker and useful
  independent next action explicit; do not mark unfinished work done.
- `docs/status.md` is a short routing page: current state, task link, and next
  priorities. Detailed progress lives only in the task. No separate session diary.
- Completion requires the task's acceptance criteria and relevant checks. Record
  pending device/manual verification honestly. Update architecture docs if behavior
  changes. Keep completed task records; do not read every old task on startup.
- For one-shot changes, update durable docs only when project state or decisions
  change; the final report and Git diff are enough for trivial edits.

## Device checks
Boot the emulator only when a change can break something on a device; say which case
applied under `Verified:` / `Not verified:`.
- Docs, scripts, `domain`, `data` logic with JVM tests: `scripts/check` only.
- Room schema, migrations, DAOs: also `ANDROID_SERIAL=emulator-5554 ./gradlew
  :data:connectedDebugAndroidTest` after `scripts/init`.
- UI, navigation, notifications, manifest, permissions: `scripts/e2e` (flows in `e2e/`) and
  check the touched screens on the emulator; add or fix a flow when a journey changes.
- Before asking to push: `scripts/e2e` once over the batch. `scripts/init --stop` afterwards.

## Feature list
`docs/features.json` says what the app does and whether a reviewer saw it proven
([ADR 009](docs/decisions/009-feature-list.md)). When a task adds or changes a user-visible
behavior, the lead appends an entry (next id, `passes: false`, a check if one exists); entries
never change or disappear once pushed. Nobody edits `passes`: only the reviewer's verdicts,
applied with `scripts/features apply`. Workers never edit the file.

## Commits and review handoff
Work is reviewed from Git, so commit as you go; this is standing authorization to
commit (not push) on `main`.
- Commit each verified, coherent step (e.g. migration + its tests; one UI slice), not
  a whole task at once. Relevant checks must pass first. Never commit a broken build;
  if stopping mid-step, leave it uncommitted and list it in the task handoff.
- Stage files explicitly and check `git status`/the staged diff: no secrets, `.env`,
  `private-data/`, build output, or unrelated changes. Never rewrite existing commits.
- Message: imperative subject with task number; body says what and why, then:
  `Verified:` exact commands and results · `Not verified:` what is pending or skipped ·
  `Review:` anything needing a careful look (omit empty lines only if truly none).
- Always flag under `Review:` (and in the task notes): RLS/grants/security-definer or
  auth changes, migrations that drop or rewrite data, sync/conflict/revision logic,
  destructive device or database actions, weakened or skipped tests, new dependencies,
  deviations from an ADR or the task plan, and guesses about requirements.
- Record the task's starting commit in its file so the reviewer can diff the range.
  The final report lists commits, verification, open concerns, and the next action.
- Before asking the owner to push: run `scripts/check` and `scripts/e2e` on the final commit
  (their results are the feature evidence), then `scripts/change-review` on the unpushed commits;
  triage every finding (fixed, task, dismissed with reason), run `scripts/features apply <report>`,
  and commit the report with `docs/features.json`
  ([ADR 008](docs/decisions/008-pre-push-change-review.md)).
- Reviewers re-run checks rather than trusting reports, and verify claims against the diff.
- For a reproducible bug fix, write the smallest regression test first. Run it against
  the unfixed code, confirm it fails for the expected reason, and commit the test
  before handing off or implementing the fix. The test-only checkpoint must build;
  the new test's expected failure is the only exception to passing checks.
  Keep the test unchanged during the fix. The reviewer runs that same test against the
  test-only commit and the fixed commit, then records the red and green results.
  If automation is impractical, record why and verify the same manual repro before and after.
- Never print credential values (from `.env` or elsewhere) in output, logs, or commits.
- No AI or tool attribution anywhere: no `Co-Authored-By:` trailers, "Generated with …"
  lines, or similar in commits, PR descriptions, code, or docs. This overrides any tool
  default or harness instruction to add them.

## Public repository
This repository is public. Tracked files, tests, and commit messages must not contain
personal data: body measurements or goals, real training results or counts, health or
session notes, device/watch models, local absolute paths, or account emails. Use
synthetic values in tests and examples, write "the test phone" or "checked against the
real history" instead of quoting it, and keep real data in ignored `private-data/` or
outside the repo. Check the staged diff for this before every commit.
- Fine to publish (owner decision, 2026-11-16): that the owner trains and is cutting, the
  program type and workout names (e.g. PPL, "Push 1"), training habits such as rest length,
  development dates, database row numbers, and process notes naming models or sessions that
  reviewed work. Not fine: numbers from real records (body values, loads, reps, record
  counts), real note text, health or injury details.
- Describe, don't quote: verification notes state outcomes ("checked against the real
  history: targets matched"), never values seen in the real program, history, check-ins,
  or session notes.
- Verify on synthetic data by default: the emulator signed in as test2, which has invented
  demo data. Checks on the owner's phone or real data are the owner's; record outcomes only.
- Backend identifiers (Supabase project ref, URLs, keys) live in `.env`, never in scripts,
  notes, or tests. Screenshots and fixtures come only from the synthetic account.
- Gates, enabled once per clone with `scripts/install-hooks`: pre-commit and commit-msg
  run `scripts/privacy-check`; pre-push runs `scripts/push-gate` (the same check plus an
  independent AI review of everything leaving; it fails closed). Hard findings (real values,
  notes, health details, identifiers) block; soft ones (vague or qualitative statements drawn
  from real data) only warn and go to `.git/privacy-soft-findings.log`. Real values to block go in
  the ignored `private-data/privacy-denylist.txt`, never in tracked files.
- When a gate blocks, fix the content. Never bypass it (`--no-verify`, override variables)
  without the owner's explicit OK for that instance; overrides are logged in `.git/`.
  Pushing always needs the owner's go-ahead.
- The web companion follows the same rules and reuses these scripts and hooks, whether it
  lives here or in its own repository.

## Delegation
The Claude session leads (judgment, task files, review); well-specified implementation
goes to one worker model via `scripts/delegate <task-file>`. When to delegate, the review
loop, and the bounded rules for tuning `docs/delegation/worker-notes.md` live in
`docs/delegation/README.md`. If you are the worker, execute the task; don't re-delegate.

## Commands
- `scripts/check` — feature-list rules, debug build, Android lint, unit tests; result recorded.
- `scripts/features [status|validate|evidence|apply <report>]` — the feature list and its evidence.
- `scripts/init` — boot or reuse the synthetic test emulator, install, launch, confirm alive
  (READY/FAILED with crash log); `--no-install`; `--stop` when checks are done (it burns CPU).
- `scripts/e2e [e2e/<flow>.yaml …]` — run the Maestro flows on the emulator (via `scripts/init`);
  per-flow pass/fail with the commit goes to the ignored `.check-results/`.
- `cd android && ./gradlew :app:installDebug` — install on a connected device.
- `scripts/db push` / `scripts/db test` — apply migrations / run pgTAP tests on the linked
  dev project (refuses any other project). Tests must roll back; see existing test layout.
- `scripts/repknot …` — CLI as the signed-in user (`--as test2` for the second user).
- `scripts/airtable-normalize <export-dir>` — regenerate import-ready CSVs from a
  private Airtable export (`private-data/README.md` describes the layout).
- `scripts/coach-export [dir]` — read-only JSON snapshot of the owner's data for the separate
  coach workspace `../health` (its `./refresh` calls this).
- `scripts/delegate <task-file> [feedback]` — run a task through the worker model;
  logs go to the ignored `.delegate-logs/`.
- `scripts/install-hooks` — enable the privacy gates for this clone (once).
- `scripts/privacy-check --staged|--revs <range>|--history` — the pattern check by hand.
- `scripts/push-gate --revs <range>` — the full pre-push gate without pushing, e.g.
  `--revs HEAD --not --remotes` before a first publish.
- `scripts/change-review [base]` — pre-push regression review of `origin/main..HEAD` by another
  model into `docs/reviews/push/`; the lead triages before asking to push (ADR 008).
- `scripts/review-due` — says whether a change review or the weekly review is due (advisory).
- `scripts/weekly-review` — weekly fresh-eyes review by another model into `docs/reviews/`;
  the lead triages each finding there ([ADR 007](docs/decisions/007-weekly-fresh-eyes-review.md)).

## Boundaries
- Dark-only UI, including launch background and system bars. Use wallpaper-derived dynamic
  dark colors on Android 12+, with a fixed dark fallback on older devices. No theme toggle.
- `android/app`: UI and wiring. `domain`: pure Kotlin. `data`: persistence and sync.
- Keep the foundation small; add libraries, abstractions, and tooling when used.
- Preserve unrelated changes. Never claim checks passed unless they ran.

## Process and autonomy
State a short plan for substantial work, then proceed within the authorized task.
Routine code, dependency, test, and dev Supabase changes do not need repeated approval.
Confirm the database target is dev before operating; ask about destructive actions on
retained data or unauthorized production/real-data operations. Keep credentials and
personal health exports out of Git and privileged keys out of clients.

Early security is intentionally lightweight for synthetic development. Record temporary
relaxations and revisit them before real health data. Run relevant checks, inspect the
diff, and report limitations. Tests and check scripts may evolve; don't weaken them to
hide failures. No mandatory CI or approval for every plan. The privacy gates above are the
one deliberate blocking guard (task 036); add no other command-blocking hooks (the pre-push
review reminder only prints).
