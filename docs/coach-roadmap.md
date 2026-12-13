# Implementation order for 082

[082](tasks/082-autonomous-coach.md) owns scope and outcome status. Follow its
current child, not the highest task number. Each row is a stopping point to
check that the owner has less work, not a mandate to build a new subsystem.

| Order | Slice and integration | Decision before moving on |
|---|---|---|
| 1 | [083](tasks/083-coach-judgment.md): baseline the existing blind Health assessment, then test the operating principles on contrasting inputs and scoped evidence. Include phase readiness now (M1/M5). | Can it justify both restraint and a useful experiment without being told which answer to give? No writes to the phone. |
| 2 | M2: replay an existing rest decision through Health's follow-up book, including missing adherence, later comparable opportunities, interruptions, deadline and correction. | Can it distinguish an opportunity from a valid trial and explain continue, revert, inconclusive or close without the owner remembering? |
| 3 | M3/M5: verify the highest-impact open question, compare against the current plan, and prepare a conditional transition review. | Require source passages, uncertainty, independent review when strategic and explicit confirmation before changing phase. Missing intake is not a reason to invent a target. |
| 4 | M7 throughout: follow [081 pilot checks](tasks/081-live-continuity.md#pilot-exit-checks) on ordinary use. | Inspect timing, duplicate delivery, deferrals, stale notes, missed follow-ups, effort and owner usefulness. Never manufacture a live upload. Continue independent synthetic checks while waiting. |
| 5 | M4: choose one justified reversible session action. Prove it in a dry run, then in Preview and the logger with full fallback. | If advice already suffices, avoid new transport. If not, identify the exact gap, agree bounds and delivery authority before deployment. Keep permanent edits separate. |
| 6 | M6/M7: expand only after observing the prior decision. Compare alternatives across a meaningful window with the current phase held in view. | Require evidence of value, not just more activity. Stop, revert or refine if it adds work without benefit. |

## Carry forward from 051

- Reuse Progress, Finish, editable time budgets, local timers, offline logging,
  the verified export, private listener, advisory briefs and decision book.
  Do not rebuild the workspace, history reader or scheduling infrastructure.
- The old M1 numerical and M2 judgment checks feed new M1/M3/M7. Old M3
  continuity feeds M2/M7. Old M4 delivery and M5 offline safety gate new M4.
  Old M6 ordinary use feeds M7. [081](tasks/081-live-continuity.md) remains
  open for its pilot, not as the product roadmap.
- Retire the debug Home comparison in a separate UI slice; retain the underlying
  comparisons and compact Finish evidence. Keep Progress for longer trends.
  Do not change a pushed feature entry or weaken journeys to hide a removal.
- Park the isolated receiver, alternate-provider deployment, voice expansion,
  and inbox transfer. Quick input stays private and local. Consent, retention,
  deletion and replies remain prerequisites. Pilot phone voice quality is unknown.
- Keep normal app review, privacy checks and push authorization separate from
  coaching quality. Use synthetic fixtures for tracked tests and phone screenshots.
