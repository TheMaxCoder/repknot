# 082 — Autonomous personal coach

Status: in progress · Start `2b4a407` · 2026-12-13

**Current plan.** Supersedes [051](051-portable-coach.md) for priorities, not its
engineering evidence or safety constraints. Resume the [ordinary pilot checks](081-live-continuity.md#pilot-exit-checks)
under this plan, not the earlier 051 exit sequence.
Use the [implementation roadmap](../coach-roadmap.md) to pick the next slice.
This file owns outcomes and progress; the roadmap orders work; Health owns the
coaching rules and all personal conclusions. No chat transcript is needed.

## What the owner delegates

Open today's prepared workout and train. The coach does the research, decides
what merits attention, remembers why something changed and evaluates it later.
The owner supplies goals, constraints, corrections and signals the app cannot
observe. No mandatory dashboard, routine questionnaire or manual translation
from advice to settings. A quiet week can be a successful week.

Optimize for the agreed outcome over time, not maximum changes, shorter visits
or fewer gym days. Distinguish the present phase from the next. Consider the
cost of interfering with a working plan, but don't let caution excuse missing a
useful small test or an emerging problem. Compare every proposal to doing
nothing. A change in circumstances can invalidate a previously useful finding.

## Responsibilities and limits

- Health is the one private workspace. Its operating principles guide judgment;
  retain decisions, sources, corrections and follow-ups there, not in a provider
  thread. The model weighs alternatives. Code checks facts, authority, bounds,
  freshness and follow-through. Do not encode universal training thresholds.
- Repknot owns recorded facts, offline execution and local validation. Health
  automation coordinates reviews after uploads and on due dates. Today the live
  job can publish advisory briefs only. A lab receiver is not a deployed plan.
- **Target, not permission:** eventually apply low-risk, reversible session
  decisions within agreed and tested limits, with an inline reason and undo.
  Until then keep current behavior. Never overwrite history or a started workout.
  Missing, expired, conflicted or disputed advice must not block logging.
- Every lasting program publication still needs approval of the exact current
  diff. Strategic changes (including phase, goal, frequency, major volume or
  deload) require independent review and an owner decision. Nutrition is advice,
  not an automatic prescription. No inferred consent, additional provider,
  private input transfer, new spend, deployment or public release from this plan.
- Keep [ADR 010](../decisions/010-portable-coach.md), [012](../decisions/012-health-workspace.md),
  [013](../decisions/013-live-briefs.md) and [014](../decisions/014-workout-signal.md).
  Revisit [011](../decisions/011-coach-delivery.md) only for an identified delivery gap.

## Outcomes and evidence

All seven exits are open. Milestone numbers are not a requirement to finish
one before investigating the next. Prioritize a real decision over another demo.

| Outcome | Evidence required before calling it useful |
|---|---|
| M1 Judgment | Without the expected answer, distinguish hold, observe, test, intervene and defer. Explain why now, what would change the call and when to return. Catch both needless changes and missed opportunities on contrasting cases and an owner-reviewed private assessment. |
| M2 Experiment ownership | Follow a decision from a comparable baseline to a justified continuation, reversal or close. Preserve the original deadline, identify confounders, distinguish assumed adherence and invalidate corrected evidence. Recall the result in a fresh session. |
| M3 Research | Retrieve relevant primary passages without personal queries, evaluate applicability, preserve contrary evidence and reuse current findings. Compare reviewed vs unreviewed decisions for errors and cost. Withhold disputed strategic advice. |
| M4 Prepared workout | A justified session adjustment reaches the right exercise or timer before Start without retyping. Prove bounds, explanation, undo after refresh, owner override, offline/restart, stale and cross-account rejection and safe disable. Expand separately to load, reps, sets, order and duration. |
| M5 Nutrition and phases | Review the active goal and trends now. Distinguish a candidate transition from confirmation. Demonstrate a conditional nutrition recommendation, a hold when evidence is missing and a reassessment under the new baseline. No arbitrary phase clock. |
| M6 Program strategy | Compare current plan with alternatives for exercise fit, workload, recovery, duration and frequency. Show why the trade-off serves the current and long-term goals. Review, obtain exact approval and evaluate the outcome before crediting a change. |
| M7 Reliability | Trace a normal upload through wake, review or deliberate silence, phone refresh and subsequent decision. Audit numerical claims, missed follow-ups, unwanted work, corrections, deletion and recovery. Verify provider portability only after consent and a real switch. |

## Evidence so far

- [083](083-coach-judgment.md) — M1/M5 read-only assessment implemented in
  Health `94c3a4b`, tested on invented contrasts and one accepted private
  assessment. Not the live brief policy. No phase change or scheduled decision.
- [084](084-trial-opportunities.md) — M2 review trigger integrated in Health
  `d282372`. A change in set count can prompt review without implying equal
  work. Ordinary follow-through and owner usefulness remain open.

- [085](085-phase-review.md) — M1/M3/M5 principles integrated into the existing
  preliminary assessment in Health `4a66b7d`. Contrasting phase cases and a
  private shadow review passed. No separate model call on the live path. The
  critique sees the assessment; this does not guarantee the phone shows it.
- [086](086-numerical-claim-audit.md) — M7 synthetic audit reproduced acceptance
  of a false rep change despite critique approval. The narrow guard is tested
  on Health `086-rep-claim-audit`, not active in the running checkout. Other
  numerical claims remain open.
- [087](087-shared-coach-memory.md) — M1/M2/M7 interactive and upload instructions
  separated, current conclusions shared in Health `d10e327` per [ADR 015](../decisions/015-coaching-conversation-memory.md).
  Fresh synthetic conversations and a no-write advisory review passed. Ordinary
  recall, correct use of the advice and owner benefit remain unverified.
- [088](088-workout-evidence.md) — M2/M7 descriptive workout history and downstream
  comparisons in Health `2d9af1c`. See the task for the separate timer rollout gate.
- [089](089-coach-gate-and-timer.md) — first ordinary upload after `2d9af1c` traced
  2026-12-14: signal and review worked, the draft missed owner-made differences, the
  critique deferred twice and the phone kept a stale brief. Fixed with a code-built fact
  sheet, five-question gate, repair round, neutral fallback, pinned model and a
  scheduled check ([ADR 016](../decisions/016-scheduled-workout-check.md)); the same
  upload was then reviewed and published. **Integrated**; ordinary use pending.

## Resume here

The first upload after `2d9af1c` is accounted for in [089](089-coach-gate-and-timer.md).
Wait for the next ordinary upload after that repair. No extra workout, forced
publication, new feature or routine questionnaire. The owner trains and uploads
as usual. Do not use an unconfigured release-check build for this pilot.

With permission in the private workspace, confirm the phone and running service
versions, configuration and upload time. Do not credit an inactive branch. Trace
one upload through the scheduled check, decision or justified silence, readback
if published and the next Home refresh. Distinguish a missed check, stale advice
and intentional silence. Keep raw evidence and personal conclusions private.
Ask the owner only what the records cannot show: did the advice help, get in the
way or make no difference? Leave missing observations unknown.

Then revisit the same decision at its next comparable opportunity using the active
private decision book. Check the prescribed sequence, downstream effects and
adherence uncertainty. Separate return to planned work from comparable performance;
revisit the phase against new check-ins, not elapsed time. Record a justified
continue, change or close under [081](081-live-continuity.md#pilot-exit-checks).
A successful delivery alone does not establish usefulness or extend authority.

Keep the 086 branch separate until that baseline upload is observed. Reconcile
its draft and critique instructions with 087 in isolation, then rehearse the
combined guard with model-written synthetic briefs before activation;
expand coverage only for demonstrated gaps. Do not start another delivery
system or redesign the app while waiting for outcomes.

## How to work and report

For every slice name the owner task removed, new capability, actual integration
point and observable proof. Record baseline, environment, commit, checks, limits
and exact next action in its child task. Mark progress separately as **implemented**,
**tested in isolation**, **integrated**, **verified in ordinary use**, **demonstrated
useful**. Not all apply to a research slice. Do not promote one to the next.
Use the project's task statuses independently of those evidence labels.

Work one slice at a time, directly in Pi per the existing owner preference.
Before stopping update this pointer and the child handoff. Keep private evidence
in Health. Record only qualitative outcomes here. Follow AGENTS.md for checks,
privacy, separate commits and review. Do not resume unrelated harness work.
