# Unattended runs

Use this for a bounded batch, not as a new approval step for routine work.
The owner chooses the outcome and boundaries. The lead owns sequence, testing,
review, visible progress and the handoff. Keep the existing [delegation rules](../delegation/README.md).

1. **Resolve decisions up front.** Read the task, working tree and review coverage first.
   Ask together only for missing choices that affect scope, cost, privacy or authority.
   Recommend a default. Reuse answers already given. An instruction to proceed is enough
   within that scope; approval of a plan alone is not permission to publish.
2. **Agree on the finish.** State the baseline, observable result, exclusions, permitted
   reviewer and quota, time ceiling and reporting reserve. Write an ordered queue in the
   task. Each ready item has one outcome, a check and known prerequisites. Leave decisions
   and unrelated backlog out. For release work pin the base and tip, including any local
   edits that must survive. Use isolated synthetic fixtures and check for shared links.
3. **Work without supervision.** Open a plain-language local board for the owner. Show
   done, current, next, blocked and owner decisions, with the last update and expandable
   proof. Refresh it at milestones, failures, blocked decisions and handoff; stop refreshing
   when finished. The task and commits, not the board or chat, are the durable record.
   Never put private records, credentials or machine paths in the public repo.

   Keep one outcome small enough to review in full. Commit tested steps. Get an independent
   review before dependent work or deployment. Record the exact range, checks, skips and
   verdict. Split oversized diffs at commits; check for gaps and truncation. Static review
   is not a test run. Preserve [release review](../decisions/008-pre-push-change-review.md)
   and [reviewer-only evidence](../decisions/009-feature-list.md).

   If a decision, failed prerequisite or unavailable reviewer blocks an item, record the
   reason and the smallest next action. Park dependents and continue independent approved
   work. Do not buy a fallback, bypass a gate or change a live checkout. Stop early when
   nothing eligible remains. At the reporting reserve, stop starting work and save state.
4. **Show the result.** Reconcile the board with Git and checks. Give one recommendation,
   completed and blocked outcomes, evidence, remaining uncertainty and the next owner
   decision. Separate local proof from installed, live and useful. Push, phone installation
   and activation of scheduled code are separate decisions, never consequences of a green run.
