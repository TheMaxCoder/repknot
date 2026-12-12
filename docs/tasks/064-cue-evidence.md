# 064 — Reject disputed or incomplete exercise cues

Status: done · starting commit `1639c042ed12519ee5c769acb760f689f0ec2ad4`

## Outcome and scope

M5 follow-up to [060](060-exercise-cue.md) under [051](051-portable-coach.md).
Only compare the latest two exposures when neither is disputed and both have all their sets. Keep the existing date, light-day and matching rules. No changes to prefill, rotation or sync.

## Plan and progress

1. Reproduce through `SessionMappingTest` with an older matching pair. `SessionDao.history()` uses all rows. The projection assigns dates even to conflicts and drops sets lacking a unit. Either could turn weak evidence into a comparison.
2. Preserve dispute metadata on `PastSession` and omitted-set metadata on `PastExercise`. Check both exposures after selection, never skipping a newer mismatch. Drafts still have no completion date. An unrelated exercise's missing unit does not invalidate the session.
3. Rerun unchanged regression tests, build and replay checks. Record feature F024.

## Verification and handoff

- Red `ac41746`: `scripts/check` built but failed just the two new SessionMappingTest cases on the unfixed code. Both returned a comparison instead of null.
- Green: `scripts/check` passed including all eight SessionMappingTest cases and six ExerciseCueTest cases. `python3 -B -m unittest discover -s scripts/coach-eval` passed 19 tests.
- Review: conflict status and retained server snapshots are read-only evidence flags. No sync writes, revision changes, schema, DAO or UI edits. JVM logic only; no device or backend test for this fix.
- No remaining work here. Resume M6 from 051. Keep the unrelated harness edits and pending review separate.
