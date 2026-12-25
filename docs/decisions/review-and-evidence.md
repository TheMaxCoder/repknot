# Decisions: review and evidence

Status: current · Updated: 2026-12-24

What holds now for how work is reviewed before and after it leaves, and how "it works" is
recorded, with the reasons. Commands: [docs/commands.md](../commands.md). Change a decision
here in the same commit as the scripts; the commit message says what changed and why.

## 1. Pre-push change review (ADR 008)

**Decision.** Before asking the owner to push, the lead runs `scripts/change-review` on the
commits not on the remote. A model that wrote none of the code reads them read-only in a clean
temporary checkout and reports at most 5 regressions, wrong-spec results or correctness bugs,
each with a before/after scenario, plus the feature verdicts (3). Default reviewer
`claude/sonnet` through the claude CLI with read-only tools, in a session of its own; the privacy
gate and the weekly review run on Claude too (owner decision, 2026-12-25: no pi). Reports go to `docs/reviews/push/`; the lead marks
each finding fixed (commit), task (link) or dismissed (reason), adds a `Prevent:` line (what catches it
next time, at the [lowest step](../harness/verification.md) that can) and commits the report. The reviewer
also gets the steering log, so it can say a mistake was seen before, and questions the task's risk table.
`scripts/review-due` says when unpushed code is not covered by a chain of reports starting at
the remote tip (commits between two reports that changed only `docs/` do not break it); it never
blocks. Fixes for a report get one follow-up review of the fix commits
only (`scripts/change-review <reviewed head>`); its findings are fixed in the batch only for data
loss, a crash, a security problem or a fix that does not work, and otherwise become a task.

The full device suite comes after the review and its fixes, once per batch, before the push or an install
([order](../harness/verification.md#the-full-suite)). A push may skip it only for
[small fixes](../harness/verification.md#small-review-fixes) made after it passed; an install on the owner's phone
never does, and `scripts/install-phone` enforces that.

**Why.** An owner-run review once found three regressions that the author, the lead's diff
review (which compares code with the lead's own spec), the privacy gate and the weekly review
all missed; reading the code with "what did the user have before?" in mind catches them.

The cap (2026-12-20): one batch on that day took three review rounds, each forcing a full
check and device-suite rerun of about ten minutes, and the third round found nothing.

The suite moved behind the review (2026-12-24): one batch ran it three times in 49 minutes, two of them on
code that review fixes then changed, and no run found a bug.

**Rejected.** Refusing the full suite until a review covers the code (`scripts/review-due` can report a gap
that is only docs, and bookkeeping must not stop a test run; it prints a note). Reviewing every commit or task (more runs, more noise; pushes already batch
work); a blocking pre-push hook (the privacy gate is the only blocking guard); widening the
weekly review (runs after the push and dilutes both); fixing every follow-up finding before the
push (rounds without end, each with a full device run).

**Consequences.** Usually one or two reviewer runs per push plus triage; any later commit that
changes code after a report needs another (smaller) review. Minor follow-up findings wait one
push in a task. Device-only problems still depend on the emulator checks (e2e flows and `scripts/witness`).

**Revisit when** reports are mostly noise, reviews keep missing regressions found later, or a fix
that skipped the full suite breaks another screen.

## 2. Weekly fresh-eyes review (ADR 007)

**Decision.** Once a week `scripts/weekly-review` has a model that wrote none of the code
(default `claude/sonnet`) read AGENTS.md, the architecture notes, the decision files
and the commits since the last review, read-only in a clean checkout, and report at most 10
findings to `docs/reviews/YYYY-MM-DD.md`: drift between docs and code (including a decision
file the code contradicts), duplicated rules, boundary leaks, paths that can strand data. The
lead triages each finding in the same session. It is advisory and blocks nothing;
`scripts/review-due` reminds after 7 days.

**Why.** Per-change checks miss drift that only shows across several changes, and the lead
shares the blind spots of the plans it wrote.

**Rejected.** Pull requests for every change (the owner would approve their own work); a
scheduled job (needs the machine awake and the reviewer signed in). A reviewer from another model
family is more independent; the owner chose Claude only (2026-12-25).

**Consequences.** Reports are public and pass the privacy gate. The read tools are not
sandboxed; the prompt keeps the reviewer inside its checkout.

**Revisit when** weeks get skipped despite the reminder, or reports stop finding anything.

## 3. Feature list with reviewer-only pass flags (ADR 009)

**Decision.** `docs/features.json` lists user-visible behaviors, each with one check: a
Maestro flow (`scripts/e2e`) or a JVM test class (`scripts/check`), or none yet. Both scripts
record results with their commit in the ignored `.check-results/`; a result is evidence only
while `android/` and `e2e/` are unchanged since its commit. Only the change reviewer flips
`passes` (verdicts in its report, applied with `scripts/features apply`); the builder never
grades its own work. `owner_check` records the owner's phone check separately. Entries are
append-only once pushed (id, area, description, steps never change); `scripts/features
validate`, run by `scripts/check`, enforces this.

**Why.** "Works" used to live in prose that nobody could re-run, and the author judged its own
work. Models rewrite JSON less freely than Markdown.

**Rejected.** The lead flipping after re-running a check (grades its own work); flipping
automatically on a pass (a script cannot tell a check that proves nothing); Maestro-only checks
(rules are better proven by unit tests); a Markdown checklist (easy to rewrite silently).

**Consequences.** Flags lag the code by one push. `scripts/check` must run on the
commit under review, and so must the flow of every feature that should be marked proven: the reviewer cannot approve
one without evidence, and a later full run does not change a verdict. A pass on an
earlier commit counts while `android/` and `e2e/` are unchanged since (`scripts/features status`
says so), so a docs- or scripts-only commit does not force a rerun; while building, only the
touched journeys' flows run. Evidence is per flow, so after a failure `scripts/e2e --failed`
reruns just the failed flows on the same commit. A feature whose behavior is removed stays
false for good; a new entry describes the new behavior.

**Revisit when** the reviewer's verdicts prove unreliable, or the list grows too long to read.

## History

Replaces ADR 007 (weekly fresh-eyes review), 008 (pre-push change review) and 009 (feature
list). Original text: `git show ecf5870:docs/decisions/008-pre-push-change-review.md` (and
`007-…`, `009-…`).
