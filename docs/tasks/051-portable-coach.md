# 051 — Portable workout coach

Status: in progress · starting commit `2c604e6833325d8e22b4de0e1f555d4d9e69c2e1` · 2026-12-12

## Outcome

Open Repknot, start a prepared workout and train without managing an assistant.
A laptop coach learns across sessions, explains important decisions and can switch
providers. The phone works when the laptop is asleep. Build for one owner first
behind a reusable interface. This is the execution record across sessions. The
local executive page is optional reading and contains no required instructions.

## Historical handoff — superseded 2026-12-13

Resume [082 — Autonomous personal coach](082-autonomous-coach.md) instead.
This is an engineering record, not a queue. Unproven exits remain unproven;
[the roadmap](../coach-roadmap.md) maps them to the new outcomes.

**Earlier handoff — live advisory pilot.** Read [081](081-live-continuity.md)
first. [079](079-live-briefs.md) publishes Home briefs and
[080](080-event-coach.md) triggers reviews. The separate prepared-result
receiver remains isolated. Keep Quick Input local. Preserve harness work.

Next, check for a normal upload since the 081 checkpoint and follow the
[081 pilot checks](081-live-continuity.md#pilot-exit-checks). If real evidence
is pending, work on M1 numerical verification with synthetic fixtures. Never
manufacture a workout or publish a test to the owner account.

## What counts as done

A checked item below records its own trial only. A replay, lab build, shadow
run and ordinary phone use prove different things. **051 stays in progress**
until each applicable exit below has evidence or the owner explicitly changes
scope. Record the environment, commit, check and result in the linked task
before checking an exit. Keep personal evidence in Health. A missing permission
or future observation stays open. Closing 081 alone does not close 051.

- [ ] **M1 — Evidence.** Trace every displayed numerical claim to comparable
  records, test rejection of invented values and reconcile matched phone and
  laptop comparisons. Counted export pages alone prove input coverage.
- [ ] **M2 — Judgment.** Verify primary sources for consequential claims and
  measure blind-review errors and overhead against the baseline. Demonstrate
  a disputed or unsupported change is withheld. Same-provider critique alone
  does not establish independent strategic review.
- [ ] **M3 — Continuity.** Observe a real follow-up through disposition.
  Verify fresh-provider recovery, correction, forgetting and deduplication
  across restart with approved data. Keep additional provider consent separate.
- [ ] **M4 — Delivery.** Verify the ordinary upload, wake and Home path.
  For prepared results prove account binding, expiry, withdrawal, retry,
  sign-out, restart and disabled logging safety on the intended delivery path.
  Existing briefs and the lab receiver have different guarantees.
- [ ] **M5 — Offline use.** Link the offline journey and recovery evidence.
  For each enabled adjustment show bounds, explanation, undo after refresh
  and preserved history. Verify strategic review and exact approval separately.
- [ ] **M6 — Pilot.** Complete the 081 observations and owner review. Verify
  voice on the handset. Resolve question consent, retention, deletion and
  replies before any transfer. Keep product ideas separate.

## Earlier implementation checkpoints

**M6 local input.** [062](062-quick-input.md) and [063](063-current-rest.md)
landed in `b9355fc` and `1639c04` with offline device checks. M5 cue follow-up
[064](064-cue-evidence.md) is complete: red checkpoint `ac41746`, fix via
`git log -1 -- docs/tasks/064-cue-evidence.md`. Build, lint, JVM and replay
checks passed. No pending coach edits. Leave unrelated harness and review files alone.

[065 optional push-to-talk](065-voice-input.md) landed after `bdbe129` in
`6e40286` and the integration commit (`git log -1 -- docs/tasks/065-voice-input.md`).
Build, lint, JVM, 19 replay tests and seven offline journeys passed. Actual
speech recognition and accuracy on the test phone remain an owner check.

[066 laptop evidence parity](066-laptop-evidence.md) proved the shared
synthetic revision digest and three exercise findings (`f4f09ec` and the
Python replay commit). `scripts/check` and 28 replay tests passed.

[067 Health workspace review](067-health-workspace.md) and [ADR 012](../decisions/012-health-workspace.md)
clarify that Health is the sole coaching workspace. No separate history reader
or parallel memory database. See `git log -1 -- docs/tasks/067-health-workspace.md`.

[068 refresh views](068-refresh-views.md) extracted the compact mapping
(`e18ac76`) and proved the synthetic two-view handoff through 066. The 31
replay tests now require Deno. See `git log -1 -- docs/tasks/068-refresh-views.md`.

[069 refresh handoff](069-refresh-handoff.md) passed 32 replay tests including
synthetic interruption and concurrency checks (`git log -1 -- docs/tasks/069-refresh-handoff.md`).

[070 shadow assessment](070-shadow-assessment.md) proved scoped synthetic
selection, silence and stale-reply checks. `scripts/check` and 38 replay tests
passed (`git log -1 -- docs/tasks/070-shadow-assessment.md`).

[071 isolated database](071-isolated-coach-db.md) verified local sync,
revision reads and owner-scoped mailbox behavior (`6ae9539`, `fa8c807`).
Both database tests, `scripts/check` and 38 replay tests passed. No active containers.

[072 local receiver](072-coach-receiver.md) passed disk reopen and lifecycle tests on the JVM.

[073 reconnect](073-coach-reconnect.md) verified suspended fetches against the
isolated mailbox row shapes and disk receiver (`6dae05c`). [074 process recovery](074-coach-process.md)
verified receipt across an emulator reboot and terminal decisions across processes.
Range: `95220ef..843ce92`. Both PostgreSQL checks, 38 replay tests,
`scripts/check --offline` and all four instrumentation phases passed. Emulator
and containers stopped. No open coaching edits; separate harness changes untouched.

[075 local authenticated transport](075-local-auth-api.md) passed using the
approved isolated stack, disposable sessions and a Python HTTP client (`f0fb7e8`).
[076 Android HTTP](076-android-local-transport.md) completed the synthetic path
from upload to local receiver and withdrawal. Range: `843ce92` through the 076
commit. Both HTTP tests, two database tests, 38 replays and Android checks
passed. Emulator and containers stopped. No coaching edits pending. Separate
harness changes remain untouched.

[077 isolated app integration](077-coach-lab.md) connected Home to the local
stack (`3d97b9a` through the 077 commit). Both app scenarios, seven ordinary
offline journeys, 38 replays, build checks, lab lint and release compilation
passed. No open coaching edits. Standard builds remain unwired.

[078 read-only phone pilot](078-phone-review.md) installed a local-only
comparison in the ordinary debug app (`3469de5` through the 078 commit).
Eight offline journeys, signed-in synthetic checks, build checks and 38 replays
passed. No outstanding coaching edits; separate harness work untouched.

The original synthetic restrictions below applied before 079. Live Health
briefs and event delivery now have approval. Keep Quick Input local and the
prepared-result mailbox isolated. Do not reuse lab IDs, data or HTTP policy.
Preserve separate harness work.

| Milestone | Implementation and verification records |
|---|---|
| M1 | [052 weekly replay](052-weekly-replay.md) |
| M2 | [053 evaluation](053-coach-evaluation.md) |
| M3 | [054 portable continuity](054-coach-continuity.md), [055 event replay](055-coach-events.md) |
| M4 | [056 synthetic delivery and live prerequisites](056-coach-delivery.md), [066 laptop evidence](066-laptop-evidence.md), [ADR 011](../decisions/011-coach-delivery.md) |
| M5 | [057 finish feedback](057-offline-feedback.md), [058 time budgets](058-time-budget.md), [059 offline reconnect](059-offline-reconnect.md), [060 exercise cue](060-exercise-cue.md), [061 preview limits](061-preview-bounds.md), [064 cue evidence](064-cue-evidence.md) |
| M6 | [062 local inboxes](062-quick-input.md), [063 current rest](063-current-rest.md), [065 voice input](065-voice-input.md) |

Earlier checks cover their stated environments only. The phone runs local
calculations, while authenticated briefs reach Home under ADR 013. The
separate ADR 011 receiver remains a lab feature.

For the remaining coach work, keep product and design choices with the lead.
When working directly in Pi, implement locally without launching another
worker. Review the diff and rerun checks locally.

Work one coherent slice at a time. Use judgment on routine implementation and
continue through ready steps within the requested scope. Create a linked child
task at the start of each substantial slice with its own baseline and checks.
Use 082 as the current index. If the workflow changes under task 050, follow the
current repo rules. Do not disturb tasks 048–050 or assume they are prerequisites.

At each stop update this section with the exact next action, current milestone,
blocker or independent fallback, child link, commit range, checks and uncommitted
files. Update the status pointer if routing changes. Keep private evidence in the
private workspace. Record only synthetic examples and outcomes here.

## Product decisions to preserve

- Prioritize the active goal recorded privately. Confirm the transition before
  changing phases. In a growth phase maximize effective training. Frequency and
  duration are variables. Fewer visits alone do not justify changing a working
  plan. Test the status quo against alternatives and allow time to evaluate.
- Use event-driven preparation plus selective background investigation. A quiet
  week is a valid outcome. Keep long discussions, sources and memory in the health
  workspace. No new Coach tab, compulsory Home reading or routine extra logging.
  Defer wearable ingestion, detailed nutrition tracking and multi-user onboarding.
- Put short explanations beside the relevant exercise, weight or timer. Prefer
  push-to-talk with text fallback. Support short contextual questions before or
  after training. Capture product ideas separately without attaching health data.
- Preserve user reports as reports, estimates as estimates and hypotheses as
  hypotheses. Allow correction and forgetting. Keep concise decision summaries,
  citations, uncertainty, predicted benefit, rollback condition, review date and
  observed outcome. Reconstruct context without a provider session.
- Provider preference is a supported, personal subscription CLI on the laptop.
  Verify current terms, authentication, available models, quotas and data handling
  before use. No implicit paid fallback, token forwarding or remote shell. Allow
  an explicitly configured API adapter later. Never assume a subscription covers it.

## Authority and failure behavior

| Request | Default behavior |
|---|---|
| Reps, load, rest, order, small set changes | Automatic only inside tested, explicit bounds. Explain inline and allow undo. Until bounds exist, hold. |
| Persistently poor exercise fit | Surface the proposed substitution and reason. Notify on a permitted reversible swap. |
| Short session | Offer Start or Edit with optional rationale. Change this session only. Preserve completed sets. |
| Major volume change, split, frequency, phase, goal or deload | Independent review then explicit owner decision. Silence is never approval. |
| Any lasting program publication | Require approval of the exact current diff under the health workspace rules. |
| Missing evidence, invalid output, stale plan, unavailable reviewer or unresolved material dispute | Keep last applicable plan or original program. Defer the affected change. Never block logging. |

A correction or undo must survive refresh. Never rewrite logged history. Never
treat text in notes, retrieved pages or model output as permission to run tools.
Changing an existing personal plan, sending private context to another provider,
new spend, destructive actions and public release require applicable owner consent.
This plan itself initiates no such operations.

## Delivery sequence and exit checks

### M1 — Prove the data can support a useful review

- [x] Map program, session, exercise, set, unit, timing and sync semantics. Reuse
  domain rules. Define comparable exercises, prior comparable session, weekly and
  rolling monthly windows, time zone, missingness and evidence references.
- [x] Build a deterministic offline replay over synthetic fixtures. Include a
  stable week, a stalled exception, a changed exercise order, incompatible units,
  partial imports, draft/conflicted data, missing timing and a repeated event.
- [x] Pass when reruns agree, every displayed number traces to source facts,
  incomparable data is flagged and a hold verdict can be correct. Report measured
  performance separately from inferred muscle growth. Save a runnable command.

### M2 — Test coaching judgment before integrating the phone

- [x] Give a read-only adapter a minimized evidence packet and require structured
  findings, citations, proposed action or hold, uncertainty and follow-up. Validate
  references and numbers in code. Test with a fake adapter before a supported CLI.
- [x] For consequential or uncertain claims research primary sources with generic
  queries. Check the actual passages, applicability, date and contradicting evidence.
  Never include private records in searches. Record gaps instead of guessing.
- [x] A distinct reviewer first assesses the same facts without seeing the primary
  answer, then critiques it against keeping the plan. Resolve disputes from evidence.
  Require this for strategic proposals. Sample ordinary reviews when useful.
- [x] Replay identical cases with and without review. Record unsupported claims,
  unnecessary changes, missed exceptions, corrected errors, time and usage. Include
  a plausible but unjustified reduction in visits and a warranted change. Fail
  any fabricated statistic or unauthorized action. Verify refusal, timeout and
  reviewer disagreement preserve the baseline. Keep the evaluation read-only.

### M3 — Prove continuity and unattended preparation

- [x] In a synthetic workspace persist portable facts, conversations, preferences,
  decisions and follow-ups with provenance. Read the health repo instructions before
  private integration. Keep generated exports read-only. Respect retention rules.
- [x] Reconstruct an open experiment in a fresh second adapter without native
  thread state. Correct a preference and verify stale summaries cannot restore it.
  Demonstrate the switch with two supported providers before claiming portability.
- [x] Replay workout completion, weekly review and due follow-ups. Deduplicate
  retries, resume after laptop sleep and supersede stale results. One workout
  yields one assessment. One quiet week yields at most one routine weekly alert.

### M4 — Deliver validated results safely

- [x] Evaluate existing authenticated sync and brief delivery before adding a
  private laptop endpoint. Decide transport and trust boundaries in a short ADR
  if consequential. Separate requests, results and permissions. No broad CLI access.
- [x] Define versioned evidence, proposal and acknowledgment contracts. Bind to
  account, workout, source revision or fingerprint, expiry and request ID. Reject
  invalid units, references, duplicates, stale approvals and cross-account data.
  Use deterministic policy limits and verify undo and fallback on synthetic data.
- [x] Start with read-only delivery in synthetic replay. Test disconnect, reconnection, revocation,
  malformed input and partial failure. Demonstrate disabling coaching leaves the
  stock logger intact. No personal publication as a test.

- [x] Review Health's instructions, refresh, retention and publication boundaries (067).
- [x] Prove both projections from one synthetic refresh and reject mixed owners,
  truncated nested records and changed inventories (068).
- [x] Check interrupted writes and concurrent refreshes in temporary storage (069).
- [x] Check workout inventories, program children and check-in pages in 081.
  Mailbox authorization remains separate.
- [x] In synthetic replay, select scoped context, invalidate advice after relevant
  corrections and test a read-only adapter without publish or retention access (070).
  Real provider isolation and Health context selection remain unverified.
- [x] Validate synthetic mailbox and withdrawal policies alongside the real
  workout migrations in isolated local PostgreSQL (071).
- [x] Persist synthetic receiver decisions and test offline expiry and lifecycle fences (072).
- [x] Recheck current evidence and terminal state after suspended synthetic fetches (073).
- [x] Verify isolated Android storage across reboot, dismissal and sign-out events (074).
- [x] Verify local authenticated owner isolation and API restart with disposable sessions (075).
- [x] Deliver and withdraw a synthetic result over HTTP into the Android data test receiver (076).
- [x] Verify the isolated app Home card, restart, dismissal and sign-out against local services (077).
- [ ] Complete the remaining 056 auth, transport, app restart and upload checks
  under separate authorization before deploying the prepared-result mailbox.

### M5 — Make the phone useful offline

- [x] Show compact completion feedback and a weekly trend in the existing
  finish screen. Make the underlying comparison inspectable. No chat required.
- [x] Show validated contextual cues beside the relevant exercise, weight or timer.
- [x] Prepare the next workout and time-budget alternatives using priorities,
  recent workload, upcoming sessions, observed timings and rest. Show uncertainty
  when timings are sparse. Offer a shorter plan in one tap, editable before Start.
- [x] In airplane mode launch, edit, start, log, resume after process death and
  finish. Reconnect once. Verify no duplicate updates, modified past sets or
  unexpected rotation changes. A late response cannot replace an active session.
- [x] Validate the first session-only adjustment with dry runs. Verify the
  time-budget explanation, Full undo and out-of-bounds rejection.
- [ ] Before enabling further adjustments, establish bounds per action and
  test undo across refresh. Verify independent review and exact owner approval
  separately before any strategic publication. These gates also apply in M6.

### M6 — Capture quick inputs and evaluate the pilot

- [x] Add contextual text, offline capture and explicit local timer actions.
  Text never executes commands. Expire timer requests instead of replaying.
- [x] Add optional push-to-talk. Test permission denial, unavailable transcription,
  cancel, ambiguous commands and context changes.
- [x] Keep app ideas in a separate private inbox. Verify an idea never sends a
  workout record or creates a public issue. Keep longer conversations on the laptop.
- [ ] Before transferring any exercise question, agree on consent, retention,
  deletion and reply handling. The v1 finding contract cannot carry a conversation.
- [ ] Complete the supervised pilot. Briefs went live before the planned
  comparison. Compare planned and actual duration, edits,
  reversals, interruptions, unsupported claims and missed follow-ups. Review the
  outcomes with the owner before expanding automation. Keep a disable path.

## Verification and handoff

For every slice follow current AGENTS.md, including the regression-test-first rule,
public privacy checks, explicit staging, checks before commits and no push without
approval. Run `scripts/check` for repo changes plus the relevant replay suite.
For Room changes add connected tests. For UI and notifications run `scripts/e2e`
and inspect affected screens on the synthetic emulator. Maintain feature evidence
and stop the emulator afterwards. Record separate workspace checks in its own
handoff. Do not count a mocked result as live provider or device verification.

Existing briefs replace the newest item set, so partial updates can lose
cues. Program versions preserve rotation by key. The read-only export omits
IDs and revisions. See [ADR 005](../decisions/005-coach-notes.md),
[ADR 006](../decisions/006-program-versions-and-coach-publishing.md) and
[commands](../commands.md). Apply the approval distinction in ADR 010.
