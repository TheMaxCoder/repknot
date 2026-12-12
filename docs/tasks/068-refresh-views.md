# 068 — Two views from one Health refresh

Status: done · starting commit `584d3ab1ec9b57afa3d54ba86dfedaeb072245de`

## Outcome and scope

[051](051-portable-coach.md), [ADR 012](../decisions/012-health-workspace.md). Preserve compact Health output. Produce transient v1 evidence from the same synthetic input without names, notes or secondary history reads. No live refresh, expanded live query, personal files, provider or publication.

## Plan and progress

1. Extract the existing compact session mapping and verify compatibility offline, including ordering, optional fields and rounding.
2. Exercise a scoped technical projection against the real Python replay and Android frame. Test identity, field omission, changes, nested completeness and mixed owners. Keep synthetic checks separate from the live entry point.

## Decisions, verification and handoff

The existing query lacks identity and revision columns. Do not guess them or change production reads. Test raw rows shaped like the nested session tables using invented values. Extracted the pure mapper with non-mutating ordering. The same expected compact JSON passed against the pre-extraction mapping isolated from Git and the new module. `deno test --cached-only scripts/coach-sessions_test.ts`, `deno check --cached-only scripts/coach-export` (also checked a temporary `.ts` copy), Deno lint, `scripts/check` and 28 replay tests passed. Mapper checkpoint `e18ac76`.

`refresh.ts` accepts one synthetic batch bracketed by independent inventories. Verifies owner and parent links, safe revisions, identities, positions, counts and required evidence columns. The allowlisted technical view contains no names or notes. The Python test runs the Deno bridge with no permission grants, verifies both projections with identical exercise labels, reproduces the Android frame and rejects the earlier request after correction. Invalid batches yield no pair. `deno check --cached-only scripts/coach-eval/refresh-replay.ts scripts/coach-export`, `deno lint scripts/coach-eval/refresh*.ts scripts/coach-sessions*.ts`, `deno test --cached-only scripts/coach-sessions_test.ts`, `scripts/check` and `python3 -B -m unittest discover -s scripts/coach-eval` passed (31 replay tests).

Review: scope checks assume independent complete inventories and revision changes on every edit. They cannot prove those source guarantees. This is an offline contract, not an authenticated or paginated reader. No data written, no live integration or device changes. Next: fault-test the refresh handoff before relying on sequential file writes. Keep the real workspace untouched.
