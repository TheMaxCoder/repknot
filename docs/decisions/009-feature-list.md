# ADR 009 — Feature list with reviewer-only pass flags

Status: accepted · 2026-11-30 · task [049](../tasks/049-harness-blueprint-gaps.md) step 3

## Context
Whether a feature works lived only in prose: task files and `docs/status.md` said "done",
"checked on the test phone" or "owner check pending", and nothing tied those words to a check
anyone could re-run. The author of a change also judged it. Anthropic's long-running-agent
harness keeps a JSON feature list whose `passes` flag the agent may only flip after testing, and
notes that models rewrite JSON less freely than Markdown; their later planner/generator/evaluator
design lets only the evaluator decide that work passes.

## Decision
- `docs/features.json` lists user-visible behaviors (`id`, `area`, `description`, `steps`,
  `check`, `passes`, `verified_at`, `verified_by`, `owner_check`). `scripts/features --help`
  documents the fields.
- Each entry has one check: a Maestro flow (`e2e/…yaml`, run by `scripts/e2e`) or a JVM test
  class (`test:<module>:<fqcn>`, run by `scripts/check`), or `null` until one exists. Both scripts
  append results with their commit to the ignored `.check-results/`; a result is evidence for
  HEAD only if android/ and e2e/ have not changed since its commit.
- Only the reviewer flips `passes`: `scripts/change-review` (another model, read-only, ADR 008)
  gets the entries with their evidence and writes "Feature verdicts" (flip-true / flip-false),
  judging whether the check really proves the description. The lead applies them with
  `scripts/features apply <report>` in the triage commit. The builder, worker or lead, never
  flips its own work.
- `owner_check` (`pending | ok | issue`) records the owner's phone check separately; the lead
  writes it from the owner's word.
- Entries are append-only once pushed: id, area, description and steps never change and entries
  are never removed; a changed check needs a new verdict. `scripts/features validate` (run by
  `scripts/check`) enforces this and that every passing entry has a report with a flip-true
  verdict for the commit it names.

## Alternatives
- Lead flips after re-running the check: simpler, but the lead builds much of the work itself,
  so it would grade its own changes.
- Flip automatically when the check passes: a script cannot tell a check that passes without
  testing the behavior; the reviewer's judgment is the point.
- Only Maestro flows as checks: stricter, but rules such as progress statuses and body trends are
  proven better by unit tests than by tapping through screens.
- Markdown checklist in `status.md`: easier to read, easier for an agent to rewrite silently.

## Consequences
- Flags change only at pushes (one change review per push), so they lag the code by a batch.
- The reviewer cannot run the emulator; it relies on recorded results, so `scripts/check` and
  `scripts/e2e` must run on the final commit of a batch before `scripts/change-review`.
- About 15 core journeys seeded; new entries come with the tasks that add behavior. Entries
  without a check show what still lacks one.
