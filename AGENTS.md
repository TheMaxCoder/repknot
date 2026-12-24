# Repknot

Native Kotlin/Compose workout logger. Read `Repknot-PRD.md` for product scope,
`docs/architecture.md` for boundaries, and `README.md` for setup. Before editing Kotlin,
find the files in [the code map](docs/code-map.md).

## Start and resume
- Read `docs/status.md` on entry and run `scripts/review-due`; mention anything it reports.
  Follow the user's current request first.
- For “continue,” resume its linked current task; otherwise take the next ready
  item within the agreed scope. Backlog ideas are not blanket authorization.
- Read the relevant task, architecture notes, and linked decisions, then inspect
  actual files and Git status/diff when available. Notes can be stale; reconcile
  them with evidence. Do not overwrite unrelated or unfinished work.
- A new request may interrupt a task: preserve its handoff instead of erasing it.
- Start from the latest commit on local `main` (unpushed commits included) unless the task
  file names another base and why; record it as the task's starting commit. Never build on
  uncommitted changes.
- In your own clone or worktree: use the shared test emulator; the scripts and build read
  machine settings from `~/.config/repknot/local.env` when the copy has no `.env`. Never create
  an emulator or your own backend settings; if a tool can't find them, stop and ask. Hand back
  commits on a named branch ending with what still needs a live check; leave `docs/features.json`
  to the lead. Delete copies, emulators and caches you made outside the repo, or list each
  with its path and size.
- Use one implementation task at a time per working tree. Separate worktrees do not
  isolate shared files: never link a worker's `.env`, local settings or writable test
  data to the shared checkout. Check for links before delegation. Omit `.env` for
  offline checks. Stop if a required input is missing; never create or truncate it in place.
- For an unattended or multi-outcome run, follow [the working agreement](docs/harness/unattended-runs.md)
  before starting, at each checkpoint and on handoff. Small edits need no board.

## Size the work yourself
- Small, clear, locally verifiable change: implement directly; no task file.
- Dependent steps, meaningful uncertainty, or likely handoff: create or update
  `docs/tasks/NNN-short-name.md` with an execution plan and progress.
- Consequential choice that future work depends on: record it in the topic file in
  `docs/decisions/` (sync and data, navigation, review and evidence, coaching; add a topic
  only when none fits) when decided, independent of task size. Routine details need none.
- Upgrade a small task to a plan if investigation warrants it. State the choice
  briefly and proceed; classification and planning do not require approval.
- A task file contains: status, starting commit, outcome/acceptance, scope, risks, plan/progress,
  decisions/discoveries, verification, and handoff. Keep enough context to resume
  without chat history; link stable repo docs instead of copying them.
- A decision file holds only what is in force: per decision, the decision, why, rejected
  alternatives, consequences and "Revisit when". Change it in place in the same commit as
  the code, and say in the commit message what changed and why; Git keeps the old wording.

## Checkpoint and finish
- Update task notes after meaningful milestones, discoveries, and before stopping
  or handing off. Record the exact next action, blockers, unfinished changes, and
  commands/results actually verified. Do not wait until context is exhausted.
- Use task statuses: ready, in progress, blocked, done. Keep the blocker and useful
  independent next action explicit; do not mark unfinished work done.
- `docs/status.md` is a short routing page (at most 60 lines, `scripts/check-docs`): what to
  raise, one linked line per open task, holds, and next priorities. Detailed progress lives only in the task. No separate session diary.
- Completion requires the task's acceptance criteria and relevant checks. Record
  pending device/manual verification honestly. Update architecture docs if behavior
  changes. Finished task files leave once pushed: when `scripts/review-due` says so,
  run `scripts/tidy` and commit; Git keeps them (`docs/commands.md` says how to read one).
- For one-shot changes, update durable docs only when project state or decisions
  change; the final report and Git diff are enough for trivial edits.

## Checks
[Verification](docs/harness/verification.md) says which check proves what. Read it before writing a
task file, before checking a UI, data or sync change, and when triaging a review.
- Boot the emulator only when a change can break something on a device.
- To look at screens, run `scripts/witness <task file | "check" …>` and open what it names. Drive the
  emulator yourself only to debug step by step or to judge a new design.
- A mistake that returns or reaches the owner's phone gets a stronger check and a
  [steering-log](docs/harness/steering-log.md) entry.
- The full suite runs once per batch, at the end: after the change review, the look at the screens and
  every fix, before an install on the owner's phone or a push ([order](docs/harness/verification.md#the-full-suite)).
  `scripts/e2e --final` runs what is missing; then `scripts/init --stop`. Until then, run only the flows you touched.

## Feature list
`docs/features.json` says what the app does and whether a reviewer saw it proven
([review and evidence decisions](docs/decisions/review-and-evidence.md)). When a task adds or changes a user-visible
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
  deviations from a decision file or the task plan, and guesses about requirements.
- Record the task's starting commit in its file so the reviewer can diff the range.
  The final report lists commits, verification, open concerns, and the next action.
- Before asking the owner to push: run `scripts/check`, the touched flows and the flow of every feature
  that should be marked proven; their results are the feature evidence. Then run
  `scripts/change-review` on the unpushed commits; triage every finding (fixed, task, dismissed with reason; plus its `Prevent:` line), run `scripts/features apply <report>`,
  and commit the report with `docs/features.json`
  ([review and evidence decisions](docs/decisions/review-and-evidence.md)).
- If you fixed findings, rerun `scripts/check` and the affected flows, then review only the fixes
  (`scripts/change-review <reviewed head>`). From that follow-up review, fix in this batch only
  data loss, a crash, a security problem or a fix that does not work; file the rest as a task. Then the full suite (above).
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
- `scripts/check` — feature-list, docs, code-map and UI-storage rules, debug build, Android lint, unit
  tests; result and duration recorded.
- `scripts/features [status|suite|missing|validate|evidence|apply <report>]` — the feature list and its evidence.
- `scripts/init` — boot or reuse the synthetic test emulator, install, launch, confirm alive
  (READY/FAILED with crash log); `--no-install`; `--stop` when checks are done (it burns CPU).
  A forgotten emulator stops itself 30 minutes after the last `scripts/init`.
- `scripts/e2e e2e/<flow>.yaml …` — run those Maestro flows on the emulator (via `scripts/init`);
  results per flow and commit; `--failed` reruns the latest failures; `--final` completes the full suite.
- `scripts/witness <task file | "check" …>` — a cheap model checks screens on the emulator.
- `scripts/install-phone` — install on the owner's phone; refuses code the full suite has not passed.
  Never install there with Gradle directly.
- Database, CLI, data import and export, delegation, privacy and push gates, reviews:
  `docs/commands.md`.

## Boundaries
- Dark-only UI, including launch background and system bars. Use wallpaper-derived dynamic
  dark colors on Android 12+, with a fixed dark fallback on older devices. No theme toggle.
- `android/app`: UI and wiring. `domain`: pure Kotlin. `data`: persistence and sync.
- Keep the foundation small; add libraries, abstractions, and tooling when used.
- Preserve unrelated changes. Never claim checks passed unless they ran.

## Process and autonomy
State a short plan for substantial work, then proceed within the authorized task.
Routine code, dependency, test, and dev Supabase changes do not need repeated approval.
Once a task or batch is agreed, carry it through building, checks, review rounds and commits
until it is ready to push; don't stop to ask whether to continue. Stop only for a decision that
is the owner's, a blocker, or an action this file says to ask about.
Confirm the database target is dev before operating; ask about destructive actions on
retained data or unauthorized production/real-data operations. Keep credentials and
personal health exports out of Git and privileged keys out of clients.

Early security is intentionally lightweight for synthetic development. Record temporary
relaxations and revisit them before real health data. Run relevant checks, inspect the
diff, and report limitations. Tests and check scripts may evolve, but only the
owner loosens or removes a check; never weaken one to hide failures. No mandatory CI or approval for every plan. The privacy gates above are the
one deliberate blocking guard (task 036); add no other command-blocking hooks (the pre-push
review reminder only prints).
