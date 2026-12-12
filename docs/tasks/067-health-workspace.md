# 067 — Align portable coaching with Health

Status: done · starting commit `618594fbecced338b4206db790f531296d935462`

## Outcome and scope

Resolve [051](051-portable-coach.md)'s workspace and refresh boundaries before implementing a reader. Keep one coach, one retention policy and an offline phone. Review instructions and code only. No private record reads, refresh, publication, automation or changes to Health.

## Plan and progress

1. Reviewed Health's `AGENTS.md`, `refresh` and publication wrappers against `scripts/coach-export`, [ADR 010](../decisions/010-portable-coach.md), [ADR 011](../decisions/011-coach-delivery.md) and the replay contracts.
2. Record ownership, retention, publication authority and the shared input boundary. Update architecture and the active roadmap without rewriting historical trials.
3. Verify project checks and replay, then hand off the next synthetic implementation.

## Decisions and discoveries

Health already refreshes through this repository. The compact projection is intentionally lossy: exercise names instead of IDs, omitted revisions and positions, and rounded workout minutes. It cannot be reversed into delivery evidence. Derive the technical view before compaction, not by matching names or querying history a second time. The current independent queries and sequential file writes do not prove one coherent refresh.

Health's existing brief workflow can publish after a review. A read-only replay must not inherit that capability simply by running in the workspace. Durable reviews are opt-in. Conversation capture, scheduled follow-ups and phone question transfer need explicit retention and permission decisions before activation.

## Verification and handoff

[ADR 012](../decisions/012-health-workspace.md) records the decision. Updated 051, 056 and the architecture overview. `scripts/check` and `python3 -B -m unittest discover -s scripts/coach-eval` passed (28 replay tests). Health working tree remained clean. Documentation only; no emulator or live checks. Review: one shared refresh is a change to the planned revision source, not to the running exporter or auth. No prototype removed. Next isolate the existing compact projection and test the companion evidence view offline as specified in 051. Unrelated harness and review changes remain separate.
