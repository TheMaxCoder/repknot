# 055 — Replay background coaching events

Status: done · starting commit `192b30e9c82c837afd45543911b1d84277b795b6`

## Outcome and scope

Complete [051 M3](051-portable-coach.md) with a disposable synthetic queue.
Keep one current assessment per workout and one routine alert per calendar week.
Recover due follow-ups after sleep. A late worker must not supersede a corrected
input or a newer attempt. No services, live scheduling, notifications, provider
calls or user data.

## Plan and progress

- [x] Bind work to versioned synthetic inputs from [054](054-coach-continuity.md).
- [x] Test restart, lease expiry, duplicate events, weekly deduplication, late
  completion, corrected sources and forgotten dependencies.
- [x] Run checks and update the roadmap.

## Decisions, verification and handoff

Use explicit clock inputs and local atomic operations. A durable alert intent
can be tested here. Physical delivery is outside scope. Each job references a single versioned input. Editing or forgetting it
removes work and results in the same transaction, including derived follow-ups.
A host must enqueue the replacement revision. Expired claims can be retried
with an incremented attempt. Accept at most one result for the current version.
The alert key uses the supplied training date and ISO week-year. It contains no
content. A production host must scope the store by account and handle time zones,
delivery and expiry independently. Lease duration is a fixture choice.

2026-12-12: `python3 -B -m unittest discover -s scripts/coach-eval` passed 18
tests including seven event replays. `scripts/check` passed. No emulator or
real sleep needed for injected clocks and fresh database connections.
No live assessment processing, mobile delivery or unattended service tested.
No outstanding edits in this slice. Next [051 M4](051-portable-coach.md)
compares the existing sync path with a dedicated endpoint before implementation.
