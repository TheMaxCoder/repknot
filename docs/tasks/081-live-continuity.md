# 081 — Audit 051 and connect live continuity

Status: in progress. Start 597cdbe. Compare original 1a6fbe3 against standard
Android and Health 46d5766. Preserve the 079 advisory path, 080 delivery signal,
offline behavior, private inbox and explicit program approval.

Acceptance: independent live workout completeness checks, evidence-backed
decisions and follow-ups in Health, correction and review tests, explicit
scope for the remaining deployment and pilot checks. Do not publish a test.

Plan: verify source, integrate scoped evidence and retained brief decisions,
exercise review and due paths, verify the standard client boundary and hand off.
Review: authenticated export and snapshot consistency, private retention,
no change to account permissions or program publishing.

Source milestone: authenticated export now brackets paginated workouts with
independent owner inventories. Existing refreshViews rejects revision, owner
and nested-count mismatches. Live private directory export passed and compact
sessions matched the existing snapshot byte-for-byte. No technical IDs added
to ordinary files. scripts/check, python3 -B -m unittest discover -s
scripts/coach-eval (38), deno test scripts/coach-sessions_test.ts (1) passed.
Next integrate private verified reads, decisions and due work.
