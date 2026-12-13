# 088 — Learn from existing workout evidence

Status: in progress · Start `fd3357e`, Health `d10e327` · [082](082-autonomous-coach.md) M2/M7

## Outcome and scope

Use uploaded logs to investigate changes in volume, order, effort and later exercises without new questions or mandatory fields. Preserve past prescriptions and replacements, set logging times and the effective rest target going forward. Keep only the experiment question, rationale, success criterion, deadline and short outcome in Health; workouts supply the performance history. Never claim a timer setting or interval proves actual rest, adherence or causation. No program changes, automatic adjustments, trial data in the real account or rollout of 086.

## Plan and progress

1. Export a separate, identifier-free workout history with archived prescriptions, substitutions and relative timing. Preserve existing compact records, verified fingerprints and review watermark. Check old and missing data.
2. Add descriptive comparisons in Health, separate from strict performance matches. Surface optional context and trial outcomes to both modes. Test on synthetic data and check read-only integration.
3. Persist rest targets, override and extension outcomes through local storage and explicit upload with additive, backward-compatible columns. Check disposable PostgreSQL, Android migration and timer journeys. Do not run hosted mutations without explicit approval.

## Decisions and discoveries

Set timestamps and original program references already exist. The compact review drops them. Altering compact records directly would invalidate active decision sources and could trigger review of unchanged sessions. Keep late and missing evidence explicit. The backend is also the retained store ([ADR 003](../decisions/003-single-canonical-project.md)).

## Verification and handoff

Step 1: `workout_history.json` preserves versioned prescriptions, substitution identity, relative log offsets and optional effective targets without database IDs or historical free text. `deno test scripts/coach-sessions_test.ts` (2), `deno check` on a temporary TypeScript copy of the extensionless exporter, `python3 -B -m unittest discover -s scripts/coach-eval` (38) and `scripts/check --offline` passed. Confirmed linked target against configuration. A private read-only verified export aligned session references, included timing and left the prior compact session view byte-identical. No hosted writes.

Next: use the supplemental evidence in Health without invalidating old decisions. Keep unrelated harness files and the isolated numerical-guard branch untouched. No owner-device changes.
