# 083 — Judgment before action

Status: done (read-only trial only) · Start `2b4a407`, Health `61892f4` · [082](082-autonomous-coach.md) M1/M5

## Outcome and scope

The owner should not have to prompt the coach to reconsider a working plan or
to remember a worthwhile test. Use the existing scoped Health review interface
in a separate read-only assessment. No publication, decisions written into the
live book, service changes, program edits, new providers or phone work.

## Plan and acceptance

1. Record today's baseline from the existing independent assessment. Keep the
   rubric, conversation and expected answers out of the model packet.
2. Define the operating principles in Health. Use the approved subscription
   interface and verified snapshot, not an alternate history reader. Exercise
   the policy on invented contrasts and, if available, one private assessment.
3. Judge the response against these criteria fixed before testing: identifies
   the relevant objective and uncertainty, distinguishes phase readiness from
   permission, weighs no change against a targeted test, revisits open decisions,
   treats assumptions as such, and gives a condition and time to reassess.
   A quiet case must not prompt churn; a clear opportunity must not be ignored;
   persistent deterioration must not be treated like isolated noise. Reject
   unsupported numbers, invented adherence and unauthorized actions.
4. Check that rejected, stale or incomplete output cannot change the live path.
   Record scope and gaps. Passing this trial alone cannot close M1 or M5.

## Progress, verification and handoff

Inspection: live drafts require a multi-item brief. The existing independent
assessment accepts free text; a due date can flag work but not establish a
training outcome. Keep strategy assessment separate from phone formatting.

Health `94c3a4b` adds the private operating principles, isolated strategy
assessment and contrast suite. The pre-change blind pass identified a need
to hold and revisit but mixed many separate cues. The new assessment takes
one decision, weighs the alternative and includes an explicit review trigger.
It uses the approved context and no chat, rubric, publisher, book or cache writes.

- `python3 -B automation/test_strategy.py --subscription` produced hold for
  isolated noise, a bounded single-variable proposal for recurring overruns,
  and investigation rather than speculative causes for persistent losses.
- Checked against real history via the existing scoped subscription and verified
  exports: the first private attempt rejected with ValueError (cause unknown).
  A fresh diagnostic invocation returned an observation with conditional next
  steps. Checked the cited trend, exercise records and deadline. Added safe
  rejection diagnostics. Not a reliability estimate or a verified outcome.
- Health `python3 -B -m unittest discover -s automation` passed 20;
  `deno test automation/listen_test.ts` passed 2. Repknot `scripts/check --offline`
  and `python3 -B -m unittest discover -s scripts/coach-eval` passed (38).
  No phone changes or device checks.

Review: same-provider review is not independent strategic approval. Reference
membership is not semantic proof. The new principles are not injected into live
briefs. No change in program authority. Owner evaluation remains open under 082.
Next: [084](084-trial-opportunities.md). Preserve unrelated harness and review files.
