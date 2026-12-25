# Project status

Updated: 2026-12-25. A routing page: open work and what to do next. Details live in each
task; finished task files leave after they are pushed (`scripts/tidy`), and Git keeps them.

## Raise at the start of every session
Parked by the owner (2026-12-11): [050 — Work through Linear tickets and pull requests](tasks/050-pr-and-linear-flow.md).
Mention it in one line and ask whether to start; its defaults are already decided, so don't re-open them.

From 2027-01-03, once: measure [the code map](code-map.md) (added 2026-12-20). Run
`waymark --since 14d .` and compare searches per session with 24 before the map; check the
change reviews since then for a missed companion file or a broken rule the map names. Tell the
owner both results (they decide whether it joins the harness guide), then delete this paragraph.
Expires: 2027-01-31.

## Open work
- App: [109 — Home as a dashboard, no bottom tabs](tasks/109-home-dashboard.md): merged, reviewed and
  tested (2026-12-25), not pushed; install on the phone pending, then the owner's check.
- App: [109 — Home as a dashboard, no bottom tabs](tasks/109-home-dashboard.md) (design approved 2026-12-25; building on `home-dashboard`).
- App: tasks 105–108 (one-screen logger, timer button, background, strip and coach note) are pushed
  (2026-12-25) and on the phone. The owner's gym check is pending: swipe feel, readability, the chime,
  dumbbell weight steps, the background, a real coach note, the strip and a changed weight carrying.
- App: [099 — A changed rest target applies on every day and stays](tasks/099-rest-target-every-day.md) (F045 passed review; owner's phone check pending).
- App: [100 — Prove the waiting-to-upload row; a way out for a refused workout](tasks/100-upload-row-proof.md) (B built; screen proof left for F043 and F049–F051).
- App: 101 — Two logger fixes (built; F048 check left).
- Coaching: [082 — Autonomous personal coach](tasks/082-autonomous-coach.md) is the plan; for
  “continue”, resume its current child. For the next ordinary upload follow
  [082 Resume here](tasks/082-autonomous-coach.md#resume-here).
- Current coaching slice: [094 — Reviewer that sorts notes and acts within limits](tasks/094-acting-reviewer.md)
  (weekly coach live since 2026-12-23; next: check its first
  brief, then the exercise swap).
- Coaching pilot: [081 — Live continuity](tasks/081-live-continuity.md) keeps its ordinary-use pilot checks.
- Harness: [049 — Close the blueprint gaps](tasks/049-harness-blueprint-gaps.md) (steps 1–5 done;
  next: step 6, shorter AGENTS.md).
- Paused by the owner: [027 — Workout timing](tasks/027-workout-timing.md) (the rest alert does not
  buzz the watch; the next probes are in its handoff).
- Still to see on the owner's phone: an online upload after Finish on a real workout (task 095,
  pushed 2026-12-20).

## Release and phone
Phone builds and live rollout are on hold until the owner approves; they approved the 105–107 builds (2026-12-24), 108 and 109 (2026-12-25). The test emulator is
signed in as test2 again (2026-12-20). Order before a push or an install: [the full suite](harness/verification.md#the-full-suite) comes last ([review decisions](decisions/review-and-evidence.md) 1).

## Reviews
Weekly fresh-eyes review ([review decisions](decisions/review-and-evidence.md)): `scripts/weekly-review`;
the newest report is in `docs/reviews/`. `scripts/review-due` says when one is due.

## Next priorities
1. Real logging on the phone; fix what hurts in the gym.
2. The coaching plan in 082.
3. ChatGPT integration and the web companion per the PRD.
