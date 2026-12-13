# 084 — Distinguish trial opportunities from performance matches

Status: in progress · Start `3f1f16a`, Health `94c3a4b` · [082](082-autonomous-coach.md) M2

## Outcome and scope

The owner should not need to remember a test just because following the plan
makes the exercise different from the baseline. Health currently uses strict
load-vector equality for both performance comparisons and review scheduling.
A return from extra sets to the prescribed count can therefore disappear from
the opportunity threshold. Preserve strict comparisons and the date backstop.
No new storage, historical edits, publication, phone changes or training policy.

## Plan and acceptance

- Reproduce with invented records in Health, commit the failing regression first.
- Surface a separately labeled return to the approved prescription, with
  matching workout, position, metric, unit and stable load. Count each eligible
  occurrence once for deciding when to inspect evidence. Do not infer adherence,
  equivalent volume or success. Keep mismatched data out of performance trends.
- Exercise the existing guide, calendar and review context; prove continuation,
  missing evidence, correction, deadline and disposition behavior. Keep derived
  results out of the active book. Check the private case without publishing.

Review: an earlier review is not a program change. A workload difference is an
opportunity to inspect evidence, not proof of execution. Preserve account,
source and version guards. Keep unrelated harness and review changes untouched.

## Verification and handoff

Next: write the failing test in the private workspace. No results yet.
