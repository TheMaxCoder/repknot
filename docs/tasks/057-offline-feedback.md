# 057 — Offline completion feedback

Status: done · starting commit `076aa9ebaa17c71a74795ed69fbb3b312046b09b` · 2026-12-12

## Outcome and scope

[051 M5](051-portable-coach.md). Show a short local comparison when a workout
finishes, before upload. Include the weekly direction and inspectable evidence.
Keep existing actions and the active logger intact. No network dependency,
program changes, new Home content or automatic uploads.

## Plan and progress

1. Project comparable exercises from [056](056-coach-delivery.md). Test partial,
   light and mixed outcomes and avoid counting unrelated lifts as today's.
2. Load the review off the logging path. Render by the workout header with
   expandable evidence. Clear it on resume.
3. Check the feature entry, build, tests and emulator flow. Inspect the screen.

## Decisions, verification and handoff

Start from the workout's training date. Use the latest comparable exposure
per exercise for weekly direction. No causal or growth claims.

## Implementation

- Added an app-only projection of weekly findings with matched lift counts
  and a separate breakdown for this workout. Compare the latest exposure per
  exercise with the previous eligible one, preserving dated top sets in details.
  When no pair qualifies, show logged exercise coverage and eligible workout
  count. Short sessions can legitimately have no match.
- Read a consistent archive via the existing DAO only while showing a finished
  or pushed workout. Reject stale session rows and keep errors out of the
  main logging flow. No new DAO, schema, permissions or sync changes.
- Added F018 and a Maestro journey covering a local finish, process restart,
  details and resume. Unit tests for mixed signals, flat runs, insufficient
  history and light or partial work. Manual check of the initial build on the
  synthetic emulator confirmed expand and resume. Adjusted the empty state
  afterward to avoid repeating the absence of comparisons.

## Verification and handoff

- `scripts/check` passed including four new presentation tests and one new
  archive boundary test. `python3 -B -m unittest discover -s scripts/coach-eval`
  passed 19 tests. No backend access needed for comparisons.
- Booted the synthetic emulator with host graphics and verified the renderer.
  The initial full test process was interrupted before writing a report.
  Reused the installed build with airplane mode enabled and no active default
  network. The new review flow passed, including restart and resume. Inspected
  the final compact and expanded states with partial data. Matched evidence
  covered by JVM tests only. Existing flows discard leftover synthetic drafts.
- No physical device, real workout, cloud upload or remote coaching tested.
  The seven-day summary counts exercises by latest comparable pair. Session
  dates follow the selected workout rather than the device clock.
- `scripts/e2e --no-install e2e/workout-review.yaml e2e/history-opens-workout.yaml e2e/logged-set-survives-kill.yaml e2e/start-and-discard-workout.yaml`
  passed all four flows on the working tree. Restored network setting and ran
  `scripts/init --stop`. F018 awaits independent review on committed code.
  No unfinished changes in this slice. Next [051](051-portable-coach.md)
  continues with a time-budget replay.
