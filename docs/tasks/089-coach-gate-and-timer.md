# 089 — Program rest wins, coach fact gate, wake-time checks

Status: done · Start `28b550b`, Health `2d9af1c` · 2026-12-14 · [082](082-autonomous-coach.md) M1/M4/M7

## Outcome and acceptance

The first ordinary upload after 088 exposed three failures (owner-reviewed 2026-12-14):

1. **Timer.** The press timer showed 2 min for weeks although the program has
   prescribed 3 min since v4. Cause, checked on the owner's phone: one saved
   per-exercise override (set by tapping the rest target) outranks every later
   program value. Acceptance: a saved override applies only while the program rest it
   was set against is unchanged; overrides saved before this change are dropped; the
   30-second extension still works.
2. **Coach.** The draft skipped differences the owner made (an edited load, a changed
   order, the timer setting), the critique rejected it twice, and the phone kept the
   brief for the finished workout. Acceptance: code lists every material difference
   with values; the coach answers five gate questions and gives each difference a
   disposition; code rejects omissions; one targeted repair; otherwise a neutral
   "workout recorded" brief replaces the stale one and the review stays open for
   bounded retries. Model pinned to `gpt-6.3-astra`, reasoning high (owner decision).
   Today's misses become offline regression tests; a shadow replay of the real
   upload passes before activation.
3. **Schedule.** No 24/7 connection (owner decision). Check after the usual
   finish, on resume or boot if that time passed while asleep, and in the evening.

Out of scope: the app applying trial settings automatically (082 M4), retiring the
model critique (needs replay evidence first), program changes.

## Plan and progress

- [x] Regression test red in `14f075f`, fix in `0c08b45`. Installed on the owner's
      phone; the one stale rest entry (on the press) was removed on launch. Owner to
      see 3:00 on the next Push day.
- [x] Health `17e8706`: fact sheet, gate, validation, repair, neutral fallback, pinned
      model. Shadow replay 1 held on a wrong "blocked" rule (advice the app's existing
      controls support was treated as blocked); fixed. Replay 2 verified. The live
      review of the same upload then published and read back (Health `c168f75`).
- [x] Health: listener replaced by a one-shot check and a calendar timer
      ([ADR 016](../decisions/016-scheduled-workout-check.md)), Health `802f6c5`;
      installed, manual run reported no new workout.
- [x] Update 082 evidence and `docs/status.md`.

## Decisions and discoveries

- Overrides are keyed `exerciseId@programRest` when saved. The runtime map still
  carries the transient extension under the bare exercise id, which wins first.
- Calendar timers with `Persistent=true` fire on boot or resume when their time passed
  while the laptop was off or asleep. This covers "check when I come back" without a
  resident process.
- The coach could not know the app fix landed and advised tapping the timer, which
  would now switch it back to 2 min. Recorded as an owner correction in Health memory
  before the live run; the published brief says the timer follows the plan.
- Critique kept (pinned to the same model). Retire it only after more replays show the
  gate alone catches what it catches.

## Verification

- Repknot: `WorkoutTimingTest` red at `14f075f` (expected 180, was 120), green at
  `0c08b45`; `scripts/check` passed; installed on the owner's phone, stale entry
  removed on launch, no crash-buffer entries. `scripts/e2e` at `0c08b45`: all 8 flows passed (incl. current-rest, time-budget).
- Health: `python3 -B -m unittest discover -s automation` 41 passed (includes
  `test_facts` regressions on invented values); `deno test automation/check_test.ts`
  passed; two shadow replays and one live publication as above.
- Not verified: the press timer during a real workout (owner, next Push day); the
  scheduled check firing on resume (next suspend after 16:30); ordinary uploads under
  the gate.

## Handoff

Done. Next: watch the next ordinary uploads (082 resume pointer). The ADR 014 database
trigger and broadcast are unused by the laptop; removing them is a separate hosted
migration if wanted. App-applied trial settings stay with 082 M4.
