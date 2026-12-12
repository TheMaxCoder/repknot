# 054 — Replay portable coach memory

Status: done · starting commit `65a805361c712db3e0c1bf9b87eacd6a81969499`

## Outcome and scope

[051 M3](051-portable-coach.md), [ADR 010](../decisions/010-portable-coach.md).
An isolated synthetic laptop workspace retains facts, reports, preferences,
conversation, decisions and follow-ups without relying on any model session.
An independent adapter can resume an experiment after a correction and forgetting.
No personal integration, generated export edits, provider credentials, paid
fallback, mobile changes, program edits or services. Event scheduling follows
as a separate slice.

## Plan and progress

- [x] Persist current records with provenance and revisions. Invalidate dependent
  summaries and messages when a source changes. Test stale writes and restart.
- [x] Exercise a two-process handoff with fakes, then two supported providers on
  the same invented scenario. Require exact structured answers.
- [x] Verify the offline suite and project checks. Record runtime limits.

## Decisions, verification and handoff

Local SQLite for this evaluation only. Export a minimized JSON projection with
explicit dependencies. No decision about production storage. The host owns provenance. An edit removes transitively derived content and
increments tombstone revisions. Original input, copied memories, external logs
and provider retention are separate concerns. Only explicitly linked derivatives
are invalidated. Do not infer physical erasure or use this on real records.

2026-12-12: `python3 -B -m unittest discover -s scripts/coach-eval` passed 11
tests including fresh-interpreter reconstruction, concurrent stale writes,
cycle rollback, correction and forgetting. `scripts/check` passed. No device
checks for standalone synthetic tooling.

Both opt-in commands passed with separate signed-in providers. Each call uses
a fresh session with no tools. The first provider selected the exercise, the
host validated it and stored the experiment. After correction and forgetting,
a new Python process reconstructed context. The other provider recovered the
exercise, follow-up interval, revised format, absence of the forgotten report
and open status. The reverse run used a new workspace.

```sh
python3 -B scripts/coach-eval/continuity.py private-data/coach-eval/{primary,alternate}
python3 -B scripts/coach-eval/continuity.py private-data/coach-eval/{alternate,primary}
```

Adapters use the [053](053-coach-evaluation.md) protocol. Distinct paths alone
do not prove different vendors. Check the configured providers independently.
This establishes a small structured handoff only. No real data, long history,
background provider entitlement or production retention verified.
Next: replay deduplicated events and recovery after sleep in 051 M3.
