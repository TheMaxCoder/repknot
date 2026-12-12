# ADR 011 — Prepared coaching results through authenticated sync

Accepted 2026-12-12 · [056](../tasks/056-coach-delivery.md)

## Context

The laptop may sleep. A phone can have newer, unuploaded work. In
`scripts/repknot` the signed-in publisher validates a brief and resolves slugs.
The coach_notes migration restricts select, insert and delete to the owner.
`SessionSync` reads the latest publication after history, catches note failures
and still attempts uploads. `CoachNoteDao.replace` atomically replaces or clears
one global row. `RepknotApplication` binds sync to the first user. Signing out
via `CloudAccount` leaves that binding and Room intact. `CoachNotesViewModel`
observes the cache independently. A publication date cannot prove applicability.

## Decision

Reuse Supabase authentication and refresh triggers for prepared observations.
Give them a separate owner-scoped mailbox. Leave ADR 005 briefs alone.
Start with a synthetic receiver before provisioning infrastructure. In production:

- The signed-in host creates immutable requests against uploaded evidence.
  Use fresh unique request IDs even after re-enabling. Keep explicit workout
  upload intent. Never export drafts or private discussions to obtain a match.
- Only the host may package a validated result. Keep credentials and tools away
  from models. Owner RLS isolates users but cannot distinguish clients sharing a
  login. Treat even owner rows as untrusted. Require a locally reproduced scope,
  evidence and expiry before display. No free text or instructions in v1.
- Fetch by owner and request. Require one immutable result or an explicit terminal
  revocation. Missing data is not a revocation. Acknowledgments are local receipt
  or dismissal only. No approval, training edits or program publication.
- Recheck authorization and evidence at commit and display. Invalidate on account
  loss, disable, dismissal or confirmed withdrawal. Fence in-flight fetches.
  Store state atomically and retain terminal decisions across refresh and restart.
  A disconnected client learns remote withdrawal at reconnect or stops showing
  the result at expiry, whichever comes first. Never wait on coaching to log.
- Test policies with synthetic accounts before enabling transport. ADR 003's
  canonical backend contains retained data. No migration or live access here.

## Alternatives and consequences

Reusing the latest brief loses independent results and revocations. A direct
laptop endpoint adds pairing, reachability and service management to a workflow
that tolerates delay. Defer it until live questions require lower latency.
The mailbox adds storage and requires an agreed evidence projection, explicit
authorization lifecycle and retry tests. It cannot guarantee immediate offline
revocation. Any future write authority requires separate design under ADR 010.
