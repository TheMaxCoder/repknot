# ADR 012 — Health is the coaching workspace

Accepted 2026-12-12 · [067](../tasks/067-health-workspace.md). Clarifies [ADR 010](010-portable-coach.md); [ADR 011](011-coach-delivery.md) still governs delivery.

## Context

Health already owns coaching instructions, program rationale, retained reviews and the workflow for preparing briefs. Its `./refresh` calls `scripts/coach-export`. Repknot owns the recorded workouts. The current export deliberately omits identifiers and revisions needed to reject stale phone results. The synthetic memory and event trials proved behaviors, not a need for a second personal store.

## Decision

- **One coach.** Use Health's current instructions, approved context and recent retained decisions for laptop conversations and future prepared guidance. Do not fork coaching rules into Repknot. A provider session is disposable. Give each adapter only the context authorized for that job, not access to the whole workspace or publication tools.
- **One refresh, two uses.** Extend the existing refresh path. Keep the compact Health files compatible. From the same complete, owner-scoped workout rows, before compaction, derive only the fields needed for [066](../tasks/066-laptop-evidence.md). Use session and exercise IDs, never display names. Keep technical fields local to validation; do not copy notes, check-ins or conversation history into delivery evidence. Prefer transient projection over another persistent history.
- **One retention policy.** Health decides what to keep. Preserve its opt-in durable reviews. Generated exports are replaceable inputs, never memory. Reuse correction and stale-result tests from the synthetic store. Do not deploy it as a parallel journal. Future retry and receipt state may track work, not independently store coaching advice or preferences as authoritative facts.
- **Two interfaces.** The laptop handles discussion, research and decisions. The phone logs and computes offline, then shows applicable results it can validate. Version 1 selects a local finding only. It cannot answer arbitrary questions. Quick input stays local until a separately approved question path exists. Product ideas never enter coaching context.
- **Separate authority.** A background assessment may return no recommendation. It cannot run Health's interactive brief or program publishers. Existing manual brief workflows remain separate. Every program publication requires approval of the exact current change; strategic changes also require independent review.

## Alternatives

A separate reader and coaching database duplicate ownership, refresh and correction rules. Sending the entire workspace to the phone exposes unnecessary data and still cannot guarantee fresh advice. Rebuilding evidence from compact files loses identity and revision information.

## Consequences

Before delivery, prove complete owner-scoped reads including nested sets, detect truncation or changes across pages, and bind both views to one successful refresh. A failed or mixed refresh must not make an older result appear fresh. Session revisions do not cover changes to program rules, goals or retained decisions. Revalidate those dependencies before using them for broader advice; do not treat the v1 digest as sufficient. No live integration, new retention or provider access is authorized by this decision.
