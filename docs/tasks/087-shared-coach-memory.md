# 087 — Remember coaching conversations across sessions

Status: done (integration only) · Start `772a160`, Health `4a66b7d` · [082](082-autonomous-coach.md) M1/M2/M7

## Outcome and scope

A greeting in Health should be enough to resume coaching. Keep the owner's important coaching conclusions without a reminder and reuse them in a fresh conversation and the next ordinary upload review. A question is not an agreement. Discussion alone never publishes. No transcripts, app edits, provider changes, invented live uploads or program authority. Keep 086 separate.

## Plan and progress

1. Separate interactive and scheduled instructions. Reuse the private workspace, principles and follow-up book. Give both modes a bounded, correctable working memory distinct from reports.
2. Test the handoff with synthetic conversations, including correction, deletion, stale review, wrong account and isolation from the publisher. Check CLI discovery separately from the worker.
3. Check the actual installed workflow, update the pilot baseline and resume [081](081-live-continuity.md#pilot-exit-checks). Keep real observations private.

## Decisions and discoveries

The owner approved automatic retention of concise relevant conclusions in Health and reuse for advisory reviews. Long reviews remain opt-in. The worker previously parsed interactive instructions by heading and selected just the last three review notes. No additional provider, data export or deployment to the phone.

## Verification and handoff

No pending publication observed at entry. Isolated Pi sessions with invented data refreshed on greeting, retained a preference, distinguished an idea from a decision, recalled both, corrected the preference, forgot the idea and excluded an off-record detail. Health offline tests passed (27). A first synthetic subscription rehearsal carried the correction through assessment, draft and critique but failed at follow-up annotation (`Missing decision`); the draft repeated a lift. Clarified distinct items for the existing follow-up keys. With the corrected preference and same synthetic workout, a second run of the subscription through `coach.review(..., shadow=True)` completed without publication or book writes. A different interactive CLI also recalled the correction and described the publication boundary.

Health `d10e327` is on the service's main checkout. Verified `python3 -B -m unittest discover -s automation` (27), `deno test automation/listen_test.ts` (2), `python3 -B automation/memory.py show` (empty before first use) and `git check-ignore memory/active.json`. Both listener and calendar active. Repknot `scripts/check --offline` and `python3 -B -m unittest discover -s scripts/coach-eval` (38) passed. No phone code changed or emulator needed.

Review: [ADR 015](../decisions/015-coaching-conversation-memory.md) extends opt-in retention to automatically saved short conclusions, not full reviews. Selection depends on the CLI following instructions. The current working set is provided to the approved review model; removal is not retrospective deletion from other records. No provider switch tested. The owner-approved change advances the pilot baseline before the first observed ordinary review. No backfill or new timer.

Next: [082](082-autonomous-coach.md) → [081](081-live-continuity.md#pilot-exit-checks). Follow the next ordinary upload on Health `d10e327`, check treatment of any relevant conversation and confirm Home with the owner. Ordinary usefulness remains open. Do not activate 086 on the basis of this rehearsal.
