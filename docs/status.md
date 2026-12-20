# Project status

Updated: 2026-12-20. A routing page: open work and what to do next. Details live in each
task; finished task files leave after they are pushed (`scripts/tidy`), and Git keeps them.

## Raise at the start of every session
Parked by the owner (2026-12-11): [050 — Work through Linear tickets and pull requests](tasks/050-pr-and-linear-flow.md).
Mention it in one line and ask whether to start; its defaults are already decided, so don't re-open them.

## Open work
- App: [099 — A changed rest target applies on every day and stays](tasks/099-rest-target-every-day.md).
- App: [100 — Prove the waiting-to-upload row; a way out for a refused workout](tasks/100-upload-row-proof.md) (ready).
- Coaching: [082 — Autonomous personal coach](tasks/082-autonomous-coach.md) is the plan; for
  “continue”, resume its current child. For the next ordinary upload follow
  [082 Resume here](tasks/082-autonomous-coach.md#resume-here).
- Current coaching slice: [094 — Reviewer that sorts notes and acts within limits](tasks/094-acting-reviewer.md)
  (step 1 done; next: action log and undo).
- Coaching pilot: [081 — Live continuity](tasks/081-live-continuity.md) keeps its ordinary-use pilot checks.
- Harness: [049 — Close the blueprint gaps](tasks/049-harness-blueprint-gaps.md) (steps 1–4 done;
  next: step 5, module-rule check).
- Done, leaving at the next push: [097 — Push after Finish: free Done and show real failures](tasks/097-finish-push-feedback.md)
  (F043/F044 still need a recorded check).
- Paused by the owner: [027 — Workout timing](tasks/027-workout-timing.md) (the rest alert does not
  buzz the watch; the next probes are in its handoff).
- Still to see on the owner's phone: an online upload after Finish on a real workout (task 095,
  pushed 2026-12-20).

## Release and phone
Phone builds and live rollout are on hold until the owner approves. The test emulator is
signed in as test2 again (2026-12-20). Before asking to push: `scripts/check`, `scripts/e2e`,
then `scripts/change-review` on the unpushed commits ([review decisions](decisions/review-and-evidence.md) 1).

## Reviews
Weekly fresh-eyes review ([review decisions](decisions/review-and-evidence.md)): `scripts/weekly-review`;
the newest report is in `docs/reviews/`. `scripts/review-due` says when one is due.

## Next priorities
1. Real logging on the phone; fix what hurts in the gym.
2. The coaching plan in 082.
3. ChatGPT integration and the web companion per the PRD.
