# Decisions: sync and data

Status: current · Updated: 2026-12-24

What holds now for where data lives, how the phone syncs, and the shape of the data, with
the reasons. How it is built: [architecture](../architecture.md). Change a decision here in
the same commit as the code; the commit message says what changed and why.

## 1. One canonical backend (ADR 003)

**Decision.** The existing Supabase project is the canonical store for the owner's training
data, including the imported Airtable history, check-ins and context records. It keeps the
name "dev" in scripts. Synthetic data lives only in separate accounts (test2 and pgTAP users
that roll back); owner-only RLS keeps them apart. Clients use only the publishable key; no
service-role key in any client or script. Public sign-ups are off.

**Why.** By 2026-11-01 the project already held the real program and logging was starting;
the owner wanted the whole history in one place so last values and progress work from day one.

**Rejected.** A separate prod project now (duplicate setup for one user, delays the
history); importing only sessions and sets (splits the history).

**Consequences.** Migrations must preserve data; the 2026-11-01 drop-and-recreate was the
last destructive one. Experiments that need destructive changes get a scratch project.

**Revisit when** a second real user, a prod/dev split or a connector with owner privileges
(see 5) is planned; before that, review the account-wide Supabase CLI token.

## 2. Who owns local data, and the session lifecycle (ADR 001)

**Decision.**
- Server-owned cache on the phone: programs, exercises, coach notes, pushed sessions and
  check-ins. Refreshed on open, replaced in one Room transaction only after a complete,
  count-checked fetch; a failed fetch keeps the previous cache.
- Phone-owned: in-progress sessions and finished sessions not yet acknowledged. A refresh
  never overwrites them. Every edit is saved to Room immediately.
- Lifecycle `in_progress → finished → pushed` (or `conflict`). Starting a session snapshots
  its prescription, so a program change never alters an active or past session.
- Room is the local read source for every screen (past pages and trends included), so the
  app works offline and shows unuploaded workouts.

**Why.** The gym has no reliable network; drafts must never be lost, retried uploads must
never duplicate, and one writer must never silently overwrite another.

**Rejected.** Continuous row-level sync with a per-set outbox, or a sync engine such as
PowerSync (machinery and a dependency not needed while drafts live on one phone);
online-only history screens (dropped once the full history was imported).

**Consequences.** Web and other writers cannot see a workout until it is uploaded.

**Revisit when** a second device must edit the same draft.

## 3. Identity and revisions (ADR 001)

**Decision.**
- Session `id` is a UUID made on the phone at Start (writers with nothing to copy get the
  database default). It is the sync key. `number` (`#42`) is a server identity for humans
  only. Children are UUIDs; a push replaces a session's children wholesale.
- `performed_on` is an ordinary, non-unique date.
- Server per session: `revision` (bumped by a trigger on any change to the session or its
  children, so no write path skips it), `client_revision` (last phone revision applied) and
  `source` (android, web, chatgpt, cli, import). Phone per session: `local_revision`,
  `pushed_local_revision`, `base_revision`. Individual sets have no sync revisions.
- `push_session(payload, local_revision, base_revision)` in one transaction: a replay of an
  already applied push is acknowledged only while the server is still at the revision
  recorded for it (a receipt); a different server revision is a conflict and writes nothing;
  otherwise it applies the snapshot. An acknowledgement never discards newer local edits.
- Conflict: the phone keeps its copy and asks **Keep mine** (re-push on the server's
  revision) or **Take theirs**. A server-side deletion offers recreate or delete. Nothing is
  merged automatically.
- A conflict stays reachable after Done and restart: Home has a row for conflicted workouts
  not open in the logger, and the Workout page shows the same two choices for any workout. A choice
  applies only while the row is still in conflict; Keep mine also requests the upload.
- A history refresh leaves a finished workout with an upload request pending, even when the
  server already has its ID: the reply to the first upload may have been lost, and only
  `push_session` can tell a replay from a competing edit (task 102). Limits: if the session
  notes changed after the lost reply, the phone asks; if the server copy was deleted before
  the retry, the never-acknowledged workout is uploaded again.

**Why.** A server number does not exist offline, and content or date keys break on
corrections and same-day sessions; revisions are the cheapest way to detect another writer.

**Rejected.** Last write wins (a re-push would erase another writer's change); the date or
content as the key (overwrites, duplicates).

**Consequences.** Every writer must go through the revision-bumping tables or functions.

**Revisit when** automatic merging is wanted or sets need independent edits from two writers.

## 4. Uploads: Finish requests them; retries until acknowledged (ADR 001; tasks 028, 048, 095, 096, 100)

**Decision.**
- Confirming **Finish** marks the workout finished and requests its upload in one Room write
  (`finishAndRequestUpload`), then pushes. A finished workout is read-only: no set input, set
  edits or exercise-note edits; a slip is explained in the session notes.
- Until acknowledged, the push retries on app open and when the network returns; the screen
  shows "Saved on phone · uploads when online". Workouts finished before task 095 without an
  upload request keep an Upload button.
- Why workouts did not upload belongs to the shared sync, not to the screen that started it,
  so app-open, sign-in and network-return retries update and clear it too (task 103): the first
  workout push failure; if the sync stopped before the workouts, what stopped it (never
  "refused", since nothing was sent); unchanged by a cancelled sync or a check-in failure alone.
- Check-ins upload on save (every pending row, upserted by its phone ID). Deleting a check-in,
  pending or synced, removes the row and queues its ID in one Room write; refresh filters
  queued IDs and only a confirmed server delete retires them.
- A workout the server **refuses** (a 4xx other than auth, timeout or rate limit) can be
  discarded from the phone after a warning naming the sets that will be lost; whatever the
  server already has stays and returns at the next history refresh. Owner decision 2026-12-20
  (task 100). The refused list lives in memory: after a restart the next push lists it again.

**Why.** Finishing is the owner's "done": a separate Upload tap (task 028, meant for the
testing period) left finished workouts stranded on the phone. Doing both in one write means
a crash between them cannot lose the upload intent. The deletion queue stops a stale
refresh or an offline restart from bringing a deleted check-in back.

**Rejected.** Manual upload only (strands data); finish and request as two writes (a crash
between them loses the request). For a refused workout: resolving it as a conflict (more to
build and to decide for a case that should almost never happen).

**Consequences.** No in-app correction after Finish. Offline shows the calm waiting line;
other failures say why in the logger and on Home's row.

**Revisit when** the owner wants to correct sets after Finish, or another device logs workouts,
or an endpoint error (not the workout's data) actually marks a workout refused: every non-auth
4xx counts as refused, and the owner chose (2026-12-20) to handle that case only if it happens.

## 5. Other writers (ADR 001)

**Decision.** Web, CLI and coach tools write as the signed-in user through RLS-protected
tables or owner-scoped functions, never with a service-role key. A chat assistant may save
sessions only through `save_session(payload)` (validates, uses the given `ref` or a new ID,
replaces the children, sets `source`, bumps the revision, and returns a conflict when its
`expected_revision` is stale). Changes an assistant makes at the owner's request are normal
writes; autonomous suggestions need the owner's approval first (PRD §5).

**Why.** One rule set for every writer keeps conflict detection and owner isolation intact.

**Rejected.** A connector with owner (database) privileges: it would bypass RLS and could
reach every project on the account.

**Consequences.** The ChatGPT connector is not set up or verified. The phone no longer offers
Share/Copy at Finish (task 095), so the share-before-upload path (`shared_local_revision`:
adopt the assistant's server copy if the phone did not change) is reachable only from code;
The Workout page's Copy workout copies text without touching sync state.

**Revisit when** a chat or web integration is actually built: verify the connector's scope,
backups, and whether Share at Finish should return.

## 6. Training data model (ADR 002)

**Decision.**
- Per-user `exercises` with a stable `slug`; a variation that should not share history is a
  separate exercise. Comparisons use the same exercise **and** unit only.
- `unit ∈ kg | lb | plates | bodyweight`; `plates` (stack pin) is never converted; bodyweight
  has no load. `reps` in 0.5 steps, `duration_s` for timed sets, `rir` integer (a range stores
  its lower bound; raw text kept).
- Programs are immutable versions (`programs` → `program_workouts` → `program_exercises`),
  created only by `publish_program`; at most one active per user. Changing a program means
  publishing a new version.
- Sessions snapshot the prescription: `session_exercises` copy the planned values and record
  substitutions and notes; `session_sets` belong to a session exercise. The session with its
  exercises and sets is the sync unit.
- Today's workout is the next one after the latest session of the active program's
  **key** in sequence order (see coaching 3); weekdays are informational. Previous values are
  suggestions from the latest finished session with the same exercise and unit, never
  completed sets.
- Imports use `source = 'import'` and a unique `source_ref`, so re-running is idempotent;
  ambiguous originals stay in `raw`. Check-ins have their own table; health-state and habit
  entries are dated context records.

**Why.** Real history mixes kg, machine pins, bodyweight, timed and half-rep sets, and RIR
ranges; the program is a fixed sequence where a missed day shifts the week.

**Rejected.** Flat sets without session exercises (nowhere for the plan, substitutions or
notes); one JSON prescription per session (hard to query and validate); editable programs
with audit tables; weekday-based "today"; converting plates to kg.

**Consequences.** No cross-machine comparisons. Room changes since schema v4 need explicit,
tested migrations (the phone holds real workouts).

**Revisit when** load conversion between machines or a second program family is needed.

## History

Replaces ADR 001 (sync model), 002 (training data model) and 003 (single canonical project).
Their original text, including the reasoning for parts later replaced:
`git show ecf5870:docs/decisions/001-sync-model.md` (and `002-…`, `003-…`).
