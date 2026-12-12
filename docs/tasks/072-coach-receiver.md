# 072 — Durable local coaching receiver

Status: done · Start: `fa8c807` · [051](051-portable-coach.md) M4 · [ADR 011](../decisions/011-coach-delivery.md)

Outcome: synthetic receiver reopens pending requests and accepted results from disk, commits acknowledgments with decisions and never revives terminal requests on late delivery. Exercise offline expiry, sign-out, disable, edits and dismissal. No app wiring, network, real data or database changes.

Plan: serialize local transitions against the latest disk snapshot, check current access inside each operation, replay lifecycle changes with the existing synthetic fixture, run `scripts/check` and the portable replay suite.

Implemented in `CoachReceiver.kt`. Requests must be registered before fetch. Terminal slots remain on disk; signed-out or disabled callers revoke all slots, including pending ones. A single process lock serializes readers and writers across receiver instances. The snapshot includes the receipt; failed atomic replacement throws before acknowledgment. A caller-owned expiry loop rechecks after waking. No production storage or scheduling decision.

Verified: `scripts/check --offline` passed, including 14 CoachDeliveryTest cases. Six new cases cover reopen, late delivery, account loss, withdrawal, revision changes, offline expiry with clock rollback, corrupt storage and failed replacement. `python3 -B -m unittest discover -s scripts/coach-eval` passed 38 tests.

Review: account and revision checks rely on fresh local access and lifecycle events. Single-process synthetic files only; no pruning, power-loss guarantee, real account or transport. On write failure the caller must withhold display and retry invalidation before re-enabling. No emulator: data JVM only, no Android wiring. Device reboot and real reconnect remain unverified.

Handoff: exercise the 071 frame with `coachSnapshot` and a suspended synthetic fetch across receiver recreation per [051](051-portable-coach.md).
