# ADR 010 — Portable coaching with an offline workout client

Accepted 2026-12-12 for [task 051](../tasks/051-portable-coach.md). Design only.

## Context

Training must continue with the laptop asleep. The owner wants continuity across
providers, occasional independent review and very little interaction while training.
Existing [briefs](005-coach-notes.md) carry cues and [program versions](006-program-versions-and-coach-publishing.md)
preserve rotation. Neither is a conversation store or a temporary session edit.

## Decision

- Start with one private laptop workspace. It owns portable conversations, evidence,
  user corrections, decisions and follow-ups. Provider sessions are disposable caches.
  A provider adapter consumes scoped input and returns a structured proposal.
- Repknot owns recorded facts and computes comparisons and validation in deterministic
  code. The phone consumes versioned, validated coaching results, caches useful plans
  and runs logging and timers locally. A session override preserves the base program.
- Keep research, provider credentials, reviewer access and detailed records outside
  the app and public tree. Models have no direct publishing authority. A separate
  policy check determines whether to show, apply, defer or request approval.
- Require independent review and owner approval for strategic changes. The current
  coach workspace requires owner approval for **every** program publication. Apply
  that stricter rule even where ADR 006 originally allowed direct publication.
  Retain its versioning and rotation design. Local suggestions do not grant write
  access. Existing brief publication remains a separate capability.

## Alternatives

A single persistent CLI thread loses continuity when changing vendors. A hosted
API alone adds a billing dependency and still needs offline preparation. Embedding
the entire workspace on the phone exposes unnecessary context and adds interaction.

## Consequences

We need replayable evidence, stale-result detection, scoped authentication,
explicit publication boundaries and a tested fallback. Start read-only. Prove
one provider, then prove replacement. Choose transport, storage and scheduling
after the trials. Subscription compatibility is a question to verify per adapter.
