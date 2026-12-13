# 086 — Audit numerical workout claims

Status: done (isolated check only) · Start Repknot `27ff1e3`, Health `4a66b7d` · [082](082-autonomous-coach.md) M7

## Outcome and acceptance

An advisory brief must not report a made-up change in total repetitions even if
its JSON is valid and the critique accepts it. Reproduce on a synthetic verified
export. If confirmed, check this claim against the same exercise's latest
comparable logged sets before the brief can proceed. Preserve valid advice and
ordinary phone behavior; do not publish, transfer real data or alter the running
service. This slice does not claim to verify every number or natural-language
paraphrase.

## Plan and progress

1. Commit the smallest synthetic failure before fixing it.
2. Test a narrow deterministic check using the existing comparability rules,
   including a genuine claim and noncomparable evidence. Exercise the review
   path without writes.
3. Keep Health changes on `086-rep-claim-audit` in a separate worktree: the
   installed service executes the main checkout directly. Record exact checks and
   pending ordinary-use work here.

## Verification and handoff

- Health `81c9996`: `PYTHONPATH=automation python3 -B -m unittest
  test_coach.Review.test_shadow_rejects_false_rep_change_despite_approval`
  failed as expected with `ValueError not raised` on the synthetic shadow path.
- Health `d2107b2`: the same test passed unchanged. The finalized brief is now
  checked after critique approval and before recording a decision or publishing;
  corrected drafts face the same gate. A supported claim and numerical target
  passed; false, unscoped and noncomparable claims were rejected. The check
  reuses verified sets and matching workout, exercise position, unit, metric
  and loads. It does not change the phone payload, program or follow-up state.
- Health `python3 -B -m unittest discover -s automation` passed (29) and
  `deno test automation/listen_test.ts` passed (2). Repknot `scripts/check
  --offline` and `python3 -B -m unittest discover -s scripts/coach-eval`
  passed (38). No Android change, emulator, live model run or publication.

Review: the format and pattern cover a narrow class of claims. Other wording,
trends and prescriptions still rely on critique. A mismatch stops publication
and preserves the existing brief; verify ordinary model wording before rollout.

Handoff: `086-rep-claim-audit` is local and the running checkout remains at
`4a66b7d`. No completed normal review appears in the service journal since
that commit. Next follow the ordinary upload and owner Home refresh in
[081](081-live-continuity.md#pilot-exit-checks) on the current version. Then
rehearse the staged guard with model-written synthetic briefs before activating
it; track unsupported numerical claim types separately. Nothing pushed.
