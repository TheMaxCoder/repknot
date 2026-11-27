# ADR 008 — Pre-push change review

Status: accepted · 2026-11-28 · revisits the "review every task or push" alternative in
[ADR 007](007-weekly-fresh-eyes-review.md), which stays in force for weekly drift reviews.

## Context
An owner-run manual review of three unpushed commits found two coach-notes regressions (an
exercise cue lost its exercise name; the brief hid its headline) and a copy-workout header
that dropped the light-day flag. Nothing in the process would have caught them before the
push: the author checked its own work, the lead's diff review only covers delegated tasks and
compares code with the lead's own spec (one regression came from the spec), the push gate
reviews privacy only, and the weekly review looks for drift and had not run for ten days.
All three were visible by reading the code with "what did the user have before?" in mind.

## Decision
- Before asking the owner to push, the lead runs `scripts/change-review` on the commits not on
  the remote (`origin/main..HEAD`). A model that wrote none of the code (default
  `openai-codex/gpt-6.1-sol`) reads them read-only in a clean checkout and reports at most 5
  regressions, wrong-spec results or correctness bugs, each with a before/after scenario.
  Reports go to `docs/reviews/push/`; the lead triages each finding (fixed, task, dismissed)
  in the same session and commits the report with the triage.
- `scripts/review-due` says when a change review (unpushed code not covered by a chain of
  reports starting at the remote tip) or the weekly review (older than 7 days) is due. Agents run it on session start and
  mention what is due; `scripts/push-gate` prints it after the privacy gate. It never blocks.

## Alternatives
- Review every commit or task: more runs, smaller ranges, more noise; pushes already batch
  related work and are already an owner checkpoint.
- Make it blocking in the pre-push hook: AGENTS.md keeps the privacy gates as the only
  blocking guard; a flaky or noisy review should not stop a push.
- Widen the weekly review's prompt: it would still run after the push, and mixing drift with
  regressions dilutes both.
- A scheduled job for the weekly review: still needs the machine awake and the reviewer signed
  in; the session-start reminder covers skipped weeks for now.

## Consequences
- About one reviewer run per push, plus the triage. Noise is bounded by the 5-finding cap,
  required scenarios and the previous report being fed back in; tune the prompt in the
  script if reports get noisy.
- Reports are tracked and public, so they pass the privacy gate like any doc.
- Device-only problems still depend on the lead's emulator checks.
