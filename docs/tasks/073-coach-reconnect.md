# 073 — Synthetic mailbox reconnect

Status: done · Start: `95220ef` · [051](051-portable-coach.md) M4 · [ADR 011](../decisions/011-coach-delivery.md)

Outcome: verify the isolated mailbox row contract end to end through current session evidence and a reopened disk receiver. No live project, authentication, production sync, device data or UI changes.

Plan: compare pending, delivered and withdrawn fixtures with disposable PostgreSQL. Suspend a local fetch, change authorization or evidence, resume and retry after receiver recreation. Exercise cancellation, disconnect, reordered replies and withdrawal. Check the database harness, replay suite and `scripts/check --offline`.

Implemented `CoachReceiver.refresh` with an injected suspending fetch outside the disk lock. Only a registered, accessible request may fetch. The response cannot supply a new request; both row ID and complete body must match. Loss of connection is not withdrawal. Cancellation propagates and local write errors are not caught as transport loss. Review: current access and slot state are sampled again after suspension, including when the frame is missing. This does not authenticate a server.

Verified: `python3 -B scripts/coach-eval/database.py` passed both tests and left no containers. PostgreSQL returned the three expected row shapes. `scripts/check --offline` passed including ten CoachSnapshotTest cases. `python3 -B -m unittest discover -s scripts/coach-eval` passed 38. Cancellation, retry, wrong scope, disconnected reads, edits, account changes, disable, expiry, dismissal and withdrawal covered on JVM. No device, real transport or live account. Handoff: test synthetic recovery across Android test processes without launching production sync.
