# 046 — Progress: judge against the new normal, not old loads

Status: done · starting commit `718d1ac` (task was drafted against `54527fa`)

## Problem
"Needs a look" (`POSSIBLE_DECLINE` / `LoadDown`) compares the last two sessions with the
*heaviest* top load among the 3 sessions before them, with no age limit. One heavier session
weeks ago keeps an exercise flagged even after several sessions at a steady lower load
(checked against the real history: this pattern occurs). Likewise
`MovedUp`/`MoreReps` compare against every earlier session ever, so an old pre-cut load blocks
"Moved up" indefinitely. Owner decision (2026-11-28): normal = the load used most in recent
sessions; only the last 6 weeks and after any 2-week break count; a lower load held for 3
sessions is the new normal; bests are judged against the same recent window.

## Rules (all in `progress()` in `android/domain/src/main/kotlin/com/repknot/domain/Progress.kt`)
Let `normal` be today's non-light lineage, `b` = last, `a` = second last.

**R1 — recent window.** For an exposure at index `i`, `recent(i)` = exposures `j < i` such that
(a) no two consecutive normal exposures between `j` and `i` (inclusive) are ≥ 14 days apart
(i.e. `j` is in `i`'s current run), and (b) `days(normal[j].date, normal[i].date) <= 42`.

**R2 — usual load.** `before` = `recent(last index)` minus `a` (so: exposures before `a`, windowed
relative to `b`), `takeLast(3)`, keeping only those with non-null `topLoad`. `usual` = lower
median of their top loads (3 → middle value; 2 → the lower; 1 → that one; 0 → none).

**R3 — LoadDown.** `POSSIBLE_DECLINE` with `LoadDown(from = usual, to = b.topLoad)` iff `usual`
exists, `a.topLoad` and `b.topLoad` are non-null and both `< usual`, **and not** "new normal":
the last 3 normal exposures exist and share the same non-null `topLoad`. Precedence among the
`when` branches is unchanged (gap → few sessions → LoadDown → BelowUsual → improving → maintaining).

**R4 — BelowUsual.** Same as today, except `base` is drawn from the R2 window (exposures before
`a` in `recent(last index)`) instead of all of `before`.

**R5 — bests.** `best(x, earlier, p)` receives `recent(i)` instead of `normal.take(i)`. Everything
else in `best` is unchanged. `bestSessionIds`, `latestBest`, `NoNewBestSince` follow from this.

Unchanged: `BackAfterGap` (last two intervals ≥ 14 days), `FewSessions`, `readyStreak`,
`todayTarget`, `setDelta`, dips (`dipStatuses`/`dipAlert`), `attentionOrder`, all UI text.

## Acceptance (JVM tests in `android/domain/src/test/kotlin/com/repknot/domain/ProgressTest.kt`)
Use kg, same reps everywhere unless stated, sessions 7 days apart unless stated, prescription null.
1. Top loads 50, 60, 50, 50, 50, 50 → not `POSSIBLE_DECLINE` (one-off heavy is not normal).
2. 60, 60, 60, 50, 50 → `POSSIBLE_DECLINE`, `LoadDown(60.0, 50.0, KG)`.
3. 60, 60, 60, 50, 50, 50 → not `POSSIBLE_DECLINE` (held 3 sessions = new normal).
4. 60, 60, 50, 55, 55 with `before` = [60, 60, 50] → usual 60 → `LoadDown(60.0, 55.0)`.
5. Window: days 0, 13, 26, 39, 52 with loads 70, 60, 60, 60, 65 → `IMPROVING`,
   `MovedUp(65.0, KG, day 52)` (70 is > 42 days before day 52). Under the old rule it was not.
6. Gap reset: days 0, 20, 27, 34, 41 with loads 70, 60, 60, 60, 65 → `MovedUp(65.0 …)`.
7. Window excludes an old heavy from `usual`: days 0, 10, 20, 30, 40, 50, 60 loads
   80, 50, 50, 50, 60, 45, 45 → `before` (relative to day 60, before day 50) within 42 days =
   days 20, 30, 40 → [50, 50, 60] → usual 50 → `LoadDown(50.0, 45.0)` (not from 80 or 60).
8. BelowUsual still fires for a fresh rep drop at the same load (existing test stays green), and
   does not use a same-load session older than 42 days as base (add one case).
Existing tests: keep all; if an assertion changes because of R1–R5, change only that assertion
and list each one with the reason under Decisions. Do not delete or loosen unrelated tests.

## Scope
Modify only `Progress.kt` (the `progress()` function and private helpers it needs) and
`ProgressTest.kt`. Out of scope (do not modify): app module, UI text in `ProgressText.kt`, dip logic.

## Verification
- Worker: `cd android && ./gradlew :domain:test --offline`, then `scripts/check --offline`.
- Lead: re-run the local simulation against the real history (outside the repo) and confirm
  the one-off-heavy flag clears; emulator glance at Progress on test2.

## Plan and progress
- Implemented R1–R5 in the domain and added synthetic acceptance tests; existing assertions remain unchanged.
- Worker checks passed. Lead verification remains pending.

## Decisions and discoveries
- The recent window is calculated separately for each exposure; light exposures do not break a run.
- No existing test assertions required changes.

## Verification results
- `cd android && ./gradlew :domain:test --offline` — passed.
- `scripts/check --offline` — passed (debug build, lint and available unit tests).
- Lead real-history simulation and synthetic emulator glance — not run by worker.

## Handoff
- Lead: review the changes, rerun the local real-history simulation outside the repo, and glance at Progress on test2. Mark done after those checks.
- No unresolved implementation questions or unfinished code changes.

## Lead review (2026-11-28)
- Diff read against R1–R5; `./gradlew :domain:test --offline --rerun` passed in the worktree;
  cherry-picked onto `main` (worktree branch `task-046`).
- Real-history simulation (outside the repo, LoadDown rule only): false flags from older
  heavier sessions are gone; nothing is newly flagged.
- Emulator (test2): Progress screen renders normally.
- Change review follow-up: History's exercise list now labels bests "recent best", since a best
  is judged against the recent window (amends "all UI text unchanged" above).
