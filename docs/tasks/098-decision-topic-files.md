# 098 — Decisions as current topic files

Status: done · starting commit `ecf5870` · 2026-12-20

## Outcome
Owner request (2026-12-20): replace the 16 ADRs with about four topic files in
`docs/decisions/` that state only the decisions in force now, each with its reasons,
rejected alternatives, consequences and a "Revisit when" line. Decisions change in place in
the same commit as the code; the commit message says what changed and why; Git keeps the
old wording (each file's History names the commit to read it from).

## Acceptance
1. `sync-and-data.md` (ADR 001–003), `navigation.md` (004), `review-and-evidence.md`
   (007–009), `coaching.md` (005, 006, 010–016); the numbered ADR files are removed.
2. Each statement checked against the code, migrations and Health's rules; replaced parts
   dropped, not carried as "superseded" notes.
3. `scripts/check-docs` requires in each decision file a `Status:` and `Updated:` line and a
   "Revisit when" in every `## ` section; links into the old files are updated.
4. `AGENTS.md` describes the new rule; `scripts/weekly-review` asks whether a decision file
   contradicts the code; architecture lines that contradicted current decisions are fixed.
5. `scripts/tidy` no longer writes "task task NNN".

## Plan / progress
- [x] topic files (452 lines in 4 files, from 817 in 16) · [x] links and stale architecture
  lines · [x] check-docs rules · [x] AGENTS.md and weekly-review prompt · [x] tidy fix ·
  [x] scripts/check · [ ] change review before the next push (scripts changed)

## Decisions and discoveries
- Plain-text "ADR 001" mentions in migrations, code comments and scripts stay: applied
  migrations are not edited, and each topic section names the ADR numbers it replaces, so a
  search for "ADR 001" still lands on the current text.

- Checked against code and Health: upload is requested at Finish (095), not by an Upload tap;
  every program publication needs the owner's approval of the exact change (ADR 006's direct
  publishing was replaced on 2026-12-12); the resident listener (014) was replaced by the
  scheduled check (016) and the database broadcast is unused; the prepared-results mailbox
  (011) exists only in synthetic tests and `coachLab`; Share at Finish is gone, so the
  share-before-upload path (`shared_local_revision`) is unreachable from the UI and
  `WorkoutViewModel.share()` is now unused (left for task 097's cleanup or a later review).
- architecture.md said the opposite on uploads, program publishing and the listener, and
  omitted the v11→v12 Room migration; fixed. The rest of architecture.md is still a
  per-task log rather than a structure; a rewrite is a separate task if wanted.

## Verification
- `scripts/check-docs`: ok; the new rules failed on a copy without a Status/Updated line and
  with a section missing "Revisit when" (tested, then restored).
- `scripts/tidy` `plain()`: "task [038]" now stays "task 038"; a bare "[038]" still becomes
  "task 038".
- `scripts/check --offline`: see the commit.

## Handoff
Done. Next: the change review before the next push covers the scripts changed here.
