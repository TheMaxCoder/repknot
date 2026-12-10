# 050 — Work through Linear tickets and pull requests

Status: ready (parked; waiting for the owner's go) · starting commit `72a6fcb`

## Why
Every change now lands as a direct commit on `main`, and the work record lives only in
`docs/tasks/`. A team works ticket → branch → pull request → CI → merge. This task moves
Repknot to that cycle so that:
- each change has one public page (description, diff, CI, review) that outlives any agent's memory;
- tests run on a machine that isn't the agent, and `main` only takes green, owner-merged work;
- the owner practises the daily loop of a mobile team (small PRs, descriptions, review replies,
  red CI, conflicts).

Later (phase 2, not this task) an orchestrator agent leads tickets from Linear; this task only
lays the plumbing and runs a trial with the Claude session as lead.

## Decided defaults (don't re-decide; change only with a reason)
- **Tracker:** Linear, free plan, one team "Repknot" with key `REP`. Linear holds what and status;
  a `docs/tasks/` file still holds plan and progress when the sizing rule calls for one, named
  `REP-<n>-short-name.md`.
- **Linear text follows the "Public repository" rules** in `AGENTS.md`: branch names and PR links
  are public, so no real data in tickets either.
- **Branch:** one per ticket, Linear's suggested name (`rep-<n>-short-title`). Linear's GitHub
  link moves the ticket to In Progress / In Review / Done from the branch and PR.
- **Merge:** squash only, delete the branch on merge. The owner clicks merge.
- **CI:** one GitHub Actions job runs `scripts/check` (JDK 17, ubuntu runner) on every pull
  request and on pushes to `main`. `.env` is optional at build time, so no secrets go to CI.
  Emulator flows (`scripts/e2e`) stay local, run before asking to merge as today.
- **Protection on `main`:** a ruleset requiring a pull request and the CI check, blocking force
  pushes. Required approvals: 0 (GitHub doesn't let the owner approve their own PR; the merge
  click is the approval).
- **PR body:** Summary · Validation (`Verified:` / `Not verified:`, with the commit SHA) ·
  Review (the flags `AGENTS.md` lists) · Follow-ups (each filed as a new `REP` ticket, not fixed
  here) · Merge impact. No AI attribution.
- **Existing gates stay:** privacy hooks and `scripts/push-gate` run on every branch push;
  `scripts/change-review` runs on the branch before asking to merge (ADR 008 unchanged in spirit).
- **Pushing a branch still needs the owner's go-ahead** in phase 1.

## Plumbing
### Owner only (needs a browser, an account or approval)
- [ ] Create the Linear workspace and the `Repknot` team (`REP`).
- [ ] Install Linear's GitHub integration for this repository.
- [ ] Create a Linear personal API key and store it in the machine's credential store, outside
      the repo. Agents read it from there and never print it.
- [ ] Approve installing the Linear CLI (`schpet/linear-cli`, AUR `linear-cli-schpet`; not the
      AUR package called plain `linear-cli`). It's recorded in the dotfiles package inventory.
- [ ] Approve ADR 010 below, then the repository settings change.

### Agent (after the owner's go)
- [ ] ADR 010 "Tickets and pull requests": supersedes the "No mandatory CI" line and the
      "commit on `main`" authorization in `AGENTS.md`; update those sections.
- [ ] `.github/workflows/check.yml` running `scripts/check`.
- [ ] `.github/pull_request_template.md` with the PR body above.
- [ ] Repository settings via `gh`: squash only, delete branch on merge, the ruleset on `main`
      (after CI has run once, so the check name exists).
- [ ] Land all of the above as **PR #1 through the new flow** (ticket `REP-1`).

## Phase 2 rule: the lead is a role, not an agent (owner requirement, 2026-12-11)
Any agent or CLI must be able to take over as orchestrator by changing one setting, so phase 1
choices must not tie the flow to one agent:
- **The job is a file.** The lead's steps, limits and "ask the owner" cases live in one plain
  Markdown file in the repo (e.g. `docs/lead.md`), with no tool-specific syntax. A run is always
  "read `docs/lead.md` and do one pass".
- **The state is outside the agent.** Linear (status, labels, comments), GitHub (branch, PR, CI)
  and the repo. A new lead learns everything from those, never from a previous lead's chat.
- **The actions are commands.** The lead acts only through a small repo script (e.g.
  `scripts/lead status | start <ticket> | check <ticket> | note <ticket> "<text>"`). The script
  wraps the Linear CLI, `gh` and `scripts/delegate`, so swapping the lead, the Linear CLI or the
  worker each changes one place. `scripts/delegate` already works this way for workers
  (`DELEGATE_MODEL`).
- **Each lead signs its work.** Every comment the script posts names the lead that ran it, and
  each lead uses its own Linear key, so the board shows who did what after a swap.
- **The switch is one line.** Which CLI runs a lead pass (Dot, Claude, Codex, Pi, a future one)
  is a single setting next to the script, not spread through the rules.
- Phase 1 already follows this: nothing in it depends on which agent leads.

## Trial: five tickets, then judge
Run the next five pieces of work (048 is first in line) through the full cycle. After five, the
owner and the lead answer in this file:
- Did anything get lost between ticket, branch, PR and merge?
- Minutes of overhead per ticket compared with direct commits.
- Did CI or the PR review catch anything local checks missed?
- Did the owner actually read each PR, or click merge blind?
Keep, trim or drop the flow based on those answers.

## Progress
- 2026-12-11: parked. Defaults and plumbing list agreed in a dotfiles session; nothing set up yet.
- 2026-12-11: added the phase 2 rule that any agent can take the lead role.

## Handoff
Next action: ask the owner to do the "Owner only" steps, starting with the Linear workspace.
