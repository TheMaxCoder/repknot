# 089 — Program rest wins, coach fact gate, wake-time checks

Status: in progress · Start `28b550b`, Health `2d9af1c` · 2026-12-14 · [082](082-autonomous-coach.md) M1/M4/M7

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

- [ ] Regression test (red), then fix: base-qualified saved overrides. `scripts/check`,
      install on the owner's phone, confirm the press shows 3 min.
- [ ] Health: fact sheet, gate, validation, repair, neutral fallback, pinned model,
      offline tests, shadow replay on the real upload.
- [ ] Health: replace the listener with a one-shot check and a calendar timer.
- [ ] Update 082 evidence and `docs/status.md`.

## Decisions and discoveries

- Overrides are keyed `exerciseId@programRest` when saved. The runtime map still
  carries the transient extension under the bare exercise id, which wins first.
- Calendar timers with `Persistent=true` fire on boot or resume when their time passed
  while the laptop was off or asleep. This covers "check when I come back" without a
  resident process.

## Verification

(pending)

## Handoff

Next action: commit the failing regression test, then the fix.
