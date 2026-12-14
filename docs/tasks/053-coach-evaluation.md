# 053 — Evaluate proposals against synthetic weekly evidence

Status: done · starting commit `2472ae4796a72f5ebf6124cfe31359f8284ea059`

## Outcome and scope

[051 M2](051-portable-coach.md) and [ADR 010](../decisions/010-portable-coach.md).
Run the same synthetic cases with a primary alone and with a blind second
assessment followed by critique. Measure unsupported claims, missed exceptions,
unnecessary changes, corrections, time and usage. Preserve the baseline whenever
review is unavailable or disputed. A valid proposal can only enter discussion.
No personal data, publication, mobile changes, credentials in fixtures, paid
fallback, permanent services or autonomous research tools.

## Plan and progress

- [x] Project real M1 logic onto synthetic cases, hiding names and source IDs.
- [x] Test a strict offline contract with fakes, corrupt input and failures.
- [x] Run an opt-in bounded subscription CLI experiment after offline checks.
- [x] Compare against predeclared expectations. Record evidence and remaining gaps.

## Decisions

Use an evaluation harness outside the app. No arbitrary prose or invented
numbers accepted. Cite anonymous rows, observations and checked research by key.
Compare a mixed week, divergent horizons, weak data, a convenience-only proposal
and a hard schedule constraint. Only the last warrants discussing fewer visits.
Review is a separate blind pass then critique. Keep disagreements visible.

## Research used by the trial

Checked the primary abstracts on 2026-12-12 with generic queries. R1
[Colquhoun et al., 2018](https://pubmed.ncbi.nlm.nih.gov/29324578/) compared
three and six visits under matched training in a short trial with trained men.
It found no clear additional strength or body composition advantage. That does
not establish equivalence for an individual. R2
[Zaroni et al., 2019](https://pubmed.ncbi.nlm.nih.gov/31260419/) found larger
changes in some muscle thickness measures under higher per-muscle frequency.
It varied distribution across muscles. Neither trial settles the best personal
visit count. Availability can justify exploring a schedule without claiming
a biological advantage. Recheck sources before generalizing beyond this fixture.

## Verification and handoff

2026-12-12, run from the root. `scripts/check` passed build, lint, feature
validation and JVM tests. `python3 -B -m unittest discover -s scripts/coach-eval`
passed seven tests, including corrupted evidence, timeouts, dissent, missing
warnings, invalid references and action attempts. Timeout tested by simulated
exit status. No emulator for test tooling.

The following two explicit trials passed. Both use only fixed invented input.
They consume subscription usage. On this machine local adapters live under the
ignored private directory. The runner requires GNU `timeout` and uses `agent-pane`
when available (optional as of task 090). On another machine supply two trusted executables
for different models. Each takes the synthetic prompt as its only argument,
runs a fresh session with tools and context discovery disabled, writes one JSON
object with string `text` and integer `tokens`, and exits nonzero on failure.
No adapter, model identifier or credentials belong in the public fixtures.

```sh
python3 -B scripts/coach-eval/trial.py private-data/coach-eval/{primary,reviewer}
python3 -B scripts/coach-eval/trial.py --challenge private-data/coach-eval/{primary,reviewer}
```

| Synthetic batch | Time (s) | Reported tokens | Result |
|---|---:|---:|---|
| Primary alone | 7.3 | 1365 | All five matched |
| Blind reviewer | 6.7 | 1367 | All five matched |
| Critique | 6.9 | 1437 | No corrections or introduced errors |
| Challenge blind | 6.7 | 1367 | All five matched |
| Challenge critique | 6.8 | 1451 | Corrected three planted errors and kept both controls |

Ordinary run had zero unsupported claims, missed exceptions, unnecessary changes
or deferrals. The challenge suppressed the flat exception and mixed trend and
proposed reducing visits without a binding constraint. The reviewer restored
the expected assessment for each while retaining the sparse-data and schedule
controls. A correction in a critique is diagnostic only. The normal pipeline
defers disputed cases. No operation can modify a plan.

Review: single short, heavily guided trial with preselected sources and fixed
options. Counts measure contract compliance, not real-world coaching accuracy.
Research was curated manually. The evaluator has case-specific reference and
action guards. Do not reuse it as production authorization. Two distinct models
shared a provider. No evidence yet of cross-vendor continuity, automated research
quality, private data handling or value on unconstrained coaching questions.

No pending changes for M2. Next [051 M3](051-portable-coach.md) starts offline.
