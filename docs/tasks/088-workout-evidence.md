# 088 — Learn from existing workout evidence

Status: done · Start `fd3357e`, Health `d10e327` · [082](082-autonomous-coach.md) M2/M7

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

Step 2: Repknot `7adbb08`, Health `2d9af1c`. Both modes can inspect actual versions, changes in order, earlier work, set count, effort and later exercises. Comparisons are descriptive, not a relaxation of strict matches. CLI guidance records optional exceptions and concise trial conclusions in the existing private memory. Health `python3 -B -m unittest discover -s automation` (31) and `deno test automation/listen_test.ts` (2) passed. Verified `./refresh`, `python3 -B automation/workouts.py` and the installed review context against the private history, without a model call or publication. No owner-device changes.

Step 3a: nullable target (including extension) and extra seconds on the set that started the timer. Preserve existing values when legacy writers omit them for the same owner/session/set. The initial disposable run caught a missing owner expression in the replacement function; restored it. `python3 -B scripts/coach-eval/database.py` passed all four local PostgreSQL tests, including old writer preservation, isolation and override. Review: additive schema, no grant or RLS changes, existing upload function still replaces the submitted session children transactionally. No hosted writes.

Step 3b: Room 10→11 preserves old rows with unknown targets. Changes apply only to the unique latest set in an active session and bump the local revision transactionally. Explicit upload remains required. `scripts/check --offline` passed. On the synthetic host-GPU emulator `scripts/init` was ready, `cd android && ANDROID_SERIAL=emulator-5554 ./gradlew --offline :data:connectedDebugAndroidTest` passed (XML: 34 tests, 3 opt-in integrations skipped). New migration, DAO and mapping tests passed. Review: sync payload extended, no backfill, destructive upgrades or weaker tests. Install the server change before using the new app: old servers ignore the additional fields.

Step 3c: server migration `0ee76c0`, Room and sync `a92b642`. The logger captures the base on Log and records the current effective target after a normal override, one-off extension or undo. The dialog distinguishes message privacy from upload of timer settings. `scripts/check --offline` passed. `scripts/init` then `scripts/e2e --no-install` passed all eight flows in airplane mode (working tree run, not push evidence). Inspected the updated dialog. The first targeted timer flow and an independent device exercise verified stored settings via read-only SQLite queries: toggle and restore, extension and undo, process restart, then a new set at the default. A short polling window during the full batch missed that flow; direct interaction confirmed the result. `scripts/init --stop` stopped the disposable emulator. No owner phone installation.

Step 3d: with owner approval, confirmed the configured dev target and only `20261213010000` pending. `scripts/db push --yes` applied it; `supabase migration list --linked --output-format json` then matched local history. `scripts/db test --yes` passed all 138 assertions across nine rolled-back suites. A temporary variant of `008_workout_timing_test.sql` passed 14/14 assertions including a synthetic push and snapshot, an unknown target, and preservation across older phone and connector writes. A separate read confirmed the synthetic user and workout were absent after rollback. Review: hosted schema and upload function changed; no backfill or retained test upload.

Handoff: the server is ready for the updated phone build (`2e0f956`). Owner installation and ordinary use remain unverified. Follow [082](082-autonomous-coach.md) on the next natural upload. Keep the numerical guard branch separate.
