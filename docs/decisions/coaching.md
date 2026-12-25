# Decisions: coaching

Status: current · Updated: 2026-12-23

What holds now for how coaching reaches the app and what it may change, with the reasons.
The coaching rules themselves live in the private Health workspace (`../health`), not here.
How it is built: [architecture](../architecture.md). Change a decision here in the same
commit as the code; the commit message says what changed and why.

## 1. One coach in Health; Repknot owns the records (ADR 010, 012, 015)

**Decision.** Health is the single private coaching workspace: instructions, program
rationale, retained reviews, follow-ups and concise coaching conclusions. Interactive
coaching and automatic reviews use the same principles and conclusions under separate
instructions; conclusions are recorded as they arise (reports, ideas, agreements and
inferences kept apart; corrections replace, forgotten entries are removed), never chat
transcripts. Provider sessions are disposable, and each adapter gets only the context its
job needs. Repknot owns recorded workouts, offline logging, timers and deterministic
comparisons; Health reads them through `scripts/coach-export` (read-only, called by Health's
`./refresh`). Logging never waits on coaching.

**Why.** Continuity must survive switching AI providers and the laptop sleeping; a second
store or a forked rule set would drift from Health. Models are good at judgment, bad at
reproducing numbers, so numbers come from code.

**Rejected.** One long-lived CLI thread (lost when changing provider); a hosted API alone
(billing dependency, still needs offline work); the whole workspace on the phone (exposes
context, adds interaction); a separate coaching database or reader in Repknot; saving or
scanning transcripts (discloses unrelated details).

**Consequences.** Coaching rules are changed in Health, not in this repo. A saved conclusion
does not guarantee the next brief follows it.

**Revisit when** a second person is coached, or the phone needs to answer questions itself.

## 2. Briefs are what reaches the phone (ADR 005, 013)

**Decision.** The server table `coach_notes` holds briefs: a headline, an optional `based_on`
date and 1–8 items (`kind` progress, hold, technique, recovery or focus; ≤ 200 characters; an
optional exercise). Constraints enforce the shape. Briefs are append-only; the newest is
current. They are published only with `scripts/repknot publish-notes` signed in as the owner
(RLS, no privileged key). A dedicated Health job may publish a validated brief automatically:
one weekly brief of 1–3 items, due from each Sunday, and after an upload an update only when
a workout note needs an answer or a lift earned its next load (owner decision 2026-12-23).
Code refuses items that keep a load, repeat an earlier brief or cite no evidence; the model
only proposes text. Feedback and questions come from
ordinary uploaded workout notes, the only input (Quick input was removed in task 106). The phone caches only the
newest brief and opens it from Home, the logger's exercise sheet and the exercise page; opened and done marks are device-local.

**Why.** The useful outcome of a review is a few reminders for the next sessions, wanted on
the phone at a glance; a read-only cache needs no new sync or conflict handling.

**Why weekly.** A brief after every workout has little new to say, tends to repeat the plan and
cannot show patterns that take weeks. Rejected: a stronger model or a
longer interval alone, since the same rules would write the same brief.

**Rejected.** Free-form Markdown (no per-exercise relevance); one row per item (invites
partial edits); phone-side completion synced back (a second writer); waiting for a structured
results channel (4) before using automatic briefs.

**Consequences.** Notes are only as current as the last review (the card shows its date). A
new kind needs a migration and phone styling; unknown kinds display like `focus`.

**Revisit when** advice must expire, be recalled or apply itself on the phone (then see 4).

## 3. Program changes: new versions, rotation kept, owner approves the exact change (ADR 006, 010, 012)

**Decision.** Programs are immutable versions (sync-and-data 6). The rotation follows the
program **key**, not the version: today's workout counts finished sessions from every cached
version with the active program's key, matched by workout key, so workout keys stay stable
across versions. Program JSON lives in Health (`../health/programs/`). Every program
publication needs the owner's approval of the exact change; strategic changes (goal or phase,
new program, added or removed workouts, lighter weeks) also need an independent review.
Automatic jobs have no program action. Brief publication is a separate capability.

**Why.** Republishing restarted the rotation before it followed the key. The owner first
allowed direct program publishing (2026-11-14), then chose approval of each exact change once
automatic coaching began (2026-12-12): a wrong program costs real training weeks.

**Rejected.** Mutable programs (lose version history); direct publishing without approval.

**Consequences.** Renaming a workout key breaks the rotation link for that workout. A
temporary alternate workout choice resets on republish.

**Exception (task 094, owner decisions 2026-12-17 and 2026-12-20):** small reversible actions
happen automatically and are reported in the brief. In force: a workout note asking for an
exercise's rest time is applied by the review worker as a new program version with only that
rest changed (on every day the exercise appears), after the brief is verified, and logged with
the previous values in Health's action log. Undo is the laptop coach reversing from that log;
a `Coach: undo` note waits until it is needed (owner, 2026-12-20). Planned next: filing a
swapped exercise under a new catalog exercise and moving that session's sets to it.

**Revisit when** an automatic action is wrong in a way the log cannot reverse, the owner asks
for an in-app undo, or approvals become the bottleneck.

## 4. Reviews run on a schedule, not a live connection (ADR 014, 016)

**Decision.** On the laptop, a one-shot check signs in, compares a metadata digest of uploaded
workouts with its local watermark, and starts a review only on a change or while one is still
open or the weekly review is due. A user calendar timer runs it a few times a day; a time missed while the laptop sleeps runs once on resume or boot. The database still
sends an empty private broadcast per session change (migration `workout_signal`), now unused.

**Why.** The owner trains about once a day and reads advice before the next workout, so
seconds of latency buy nothing; the always-on listener dropped every few hours and failed on
boot, and the owner asked for no permanent connection.

**Rejected.** The resident listener; a resume or unlock hook (needs a resident watcher or root
hook); polling every few minutes (repeated sign-ins).

**Consequences.** An upload is reviewed within a few hours; most need no model call. A rejected
answer leaves the phone's brief as it is. Pause by disabling the timer.
Removing the unused broadcast needs a hosted migration.

**Revisit when** advice is needed during a workout.

## 5. Prepared results for the phone: designed, not deployed (ADR 010, 011, 012)

**Decision.** If the phone ever shows structured coaching results, they come through an
owner-scoped mailbox on the existing Supabase sign-in, separate from briefs: the host creates
immutable requests against uploaded evidence, only the host packages a validated result,
results carry no free text or instructions in v1 (one local finding the phone can reproduce),
and the phone rechecks scope, evidence and expiry before showing anything. Acknowledgements
are local only; no approvals, training edits or program publication. This is tested only
synthetically (local PostgreSQL and Auth, the `coachLab` build); there is no live mailbox
migration.

**Why.** A sleeping laptop and a phone with newer unuploaded work mean results must be
verifiable on the phone; owner RLS cannot tell clients sharing a login apart, so even owner
rows are untrusted.

**Rejected.** Reusing the latest brief (no independent results or revocation); a direct
laptop endpoint (pairing, reachability, service management).

**Consequences.** Briefs (2) are the live path. Deploying the mailbox needs a migration on
the canonical backend, policy tests with synthetic accounts first, and the owner's go. Before
it ships it must also prove: complete owner-scoped reads (nested sets included) with truncation
or page changes detected, and both the Health view and the evidence bound to one successful
refresh; fresh unique request IDs even after re-enabling; in-flight fetches fenced, and
terminal decisions kept across refresh and restart; a disconnected phone hides a result at
its expiry; and program rules, goals and retained decisions revalidated separately, since
session revisions do not cover them.

**Revisit when** briefs are not enough: the phone must apply, expire or withdraw advice.

## History

Replaces ADR 005 (coach notes), 006 (program versions and coach publishing), 010 (portable
coach), 011 (coach delivery), 012 (Health workspace), 013 (live briefs), 014 (workout signal),
015 (coaching conversation memory) and 016 (scheduled workout check). Original text:
`git show ecf5870:docs/decisions/010-portable-coach.md` (same pattern for the others).
