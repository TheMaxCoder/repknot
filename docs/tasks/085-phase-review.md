# 085 — Apply verified phase guidance to advisory reviews

Status: done (advisory integration only) · Start `96896b8`, Health `d282372` · [082](082-autonomous-coach.md) M1/M3/M5

## Outcome and scope

The coach should recognize when to discuss the next phase without the owner
initiating research. Use the existing assessment and critique path, not another
scheduled job. No new provider, private data category, publication authority,
program edit or inferred intake. A change of phase requires a separate decision.

## Plan and acceptance

1. Check primary sources on post-diet strategies and performance during changes
   in energy intake. Retain scope, conflicts and limitations in Health.
2. Apply the same operating principles to the existing blind review and standalone
   assessment. Include guidance in freshness checks. Test missing guidance,
   stale results and unchanged publisher boundaries.
3. Compare invented cases: an isolated threshold crossing vs a supported trend,
   with unknown intake. Acknowledge uncertainty, invite confirmation when warranted,
   reject automatic switches, arbitrary schedules and unsupported prescriptions.
4. Exercise private no-publication review and record gaps. Verify against the
   current evidence before allowing stronger claims. Record no personal facts here.

Review: changes guidance on future ordinary reviews, not their authority. Same
provider is not strategic independence. A rejected trial remains rejected.

## Verification and handoff

Health `4a66b7d` applies the principles to the existing blind assessment. It
informs the critique, not the independent draft. Snapshot freshness covers the
rules. This neither schedules a check-in-only review nor publishes a phase.

- Checked the primary preliminary post-diet randomized analysis (PMC12381988)
  and two exercise studies (PMID 33630880 and 37181269) against their abstracts.
  A direct PubMed page was incomplete; NLM EFetch provided the abstracts.
  The guide records differences in populations, outcomes and study design.
  No fixed transition length or particular calorie increase follows from these.
- Health `python3 -B -m unittest discover -s automation` passed 24, including
  missing rules and stale-review rejection; `deno test automation/listen_test.ts`
  passed 2. `python3 -B automation/test_strategy.py --phase-subscription`:
  isolated crossing prompted rechecking; sustained evidence prompted a
  discussion. Both preserved approval and withheld numerical intake targets.
- `python3 -B automation/coach.py --shadow` verified against a fresh private
  snapshot. Book, preview, retry, watermark and publish state timestamps stayed
  unchanged. A separate blind pass on the same scoped interface gave conditional
  next steps; checked the relevant sequence, comparison, active prescription,
  trend and due status. This is not verification of every numerical claim.
- Listener and calendar active. No owner program change, publication, new
  provider or device test. No automatic switch or independent strategic review.

Next: [082](082-autonomous-coach.md) routes to the ordinary pilot. Preserve
unrelated harness changes. A shadow success cannot substitute for the next
ordinary upload and owner verdict.
