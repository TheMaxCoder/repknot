# Architecture

## Foundation

Native Kotlin + Compose, dark-only regardless of system appearance. App ID currently
`com.repknot.app`; min SDK 26, compile/target SDK 36. These are initial defaults.

Workout UI uses wallpaper-derived dynamic dark colors on Android 12+, with the fixed
dark palette as fallback. The owner approved this change in task 017. One background is drawn
once at the app root (`ui/theme/Glass.kt`, task 107): a near-black base, soft glows of the
primary and tertiary containers in two corners, and a faint sheen. Screens and scaffolds are
transparent over it; cards and bottom bars are tinted glass without elevation. Whatever floats
(sheets, dialogs, menus, the exercise list, snackbars, a dragged or swiped row) is solid, with
a light primary tint. Its strengths are constants that `GlassContrastTest` checks for the fixed
scheme. Logging uses the
session's prescribed load unit, falling back to the exercise's configured default for
ad-hoc exercises. Substitutions use the replacement exercise default and do not reuse
the original start load; editing a saved set preserves its recorded unit. Unit choice is not a
per-set logging control. Bodyweight inputs omit load; no conversions are inferred.

The active workout is one full screen (task 106, `LoggerScreen.kt`). Top to bottom: a progress
line with a group of set segments per exercise and the elapsed minutes; the exercise name and set
position; the first active coach note for the exercise, cut to two lines; a
plan line and one row per set with last time beside today (`LoggerTable.kt`), where row n is set n,
today holds saved sets only and a load shows under a set when it differs from the plan line's;
weight, reps and RIR as swipeable controls (tap a number to type it); and the Log button, which is
the rest timer. The button fills towards the target behind a wave that calms down, turns warm past
it and counts on; it is the only thing that redraws each second. A free strip below it keeps the
system app-switch swipe usable. Only the table scrolls, and only when 48 dp rows cannot fit. Weight
steps through the loads recorded for that exercise and unit, with 0.5 kg (1 lb) outside them;
plates step by 1 (`LoadStep.kt`). The next set
is offered last time's values for its position, except that a weight changed today carries on;
sets left as offered keep last time's lighter or heavier pattern (`nextSuggestion`, worked out
from the saved sets).

A sideways swipe on the name and table opens the neighbouring exercise. A tap on the progress line
or a pull down on the table opens the exercise list in workout order, finished ones checked and
dimmed in place, with Edit workout, Finish, Light day and Discard. The exercise sheet (tap the
name or the note) holds the plan, coach notes, the earlier-sessions cue, per-set Edit and Delete, the rest
target and this rest's extra 30 seconds, Undo last set or Swap exercise, the exercise note with
dictation, and Session notes. Only the controls row excludes the system back gesture.

A set that completes its exercise holds the screen there: the controls show what comes next and the
button says Go to it. The next exercise opens on a tap, or by itself when the rest reaches its
target (extended or not) or has ended, once no sheet, dialog, list, typing or set edit is open.
Moving by hand ends the hold. With nothing unfinished the button finishes the workout and nothing
switches. The rule is in `ExerciseSelection.kt`; a logger without saved state derives the same
position from the newest logged set and the running rest. Undo is offered for 7 s and deletes that
set and restores the values. The button ignores taps for 400 ms after a tap and after any change of
what it does, and Log until the set is on screen. Unlogged values and unsaved exercise notes are
kept per exercise across switching, the editor, rotation and Home; values do not follow a
replacement. A force stop or removal from recents loses them.

The full-list editor moves, inserts, replaces and removes rows immediately; unlogged removals offer
undo, and logged removals need confirmation. Moves retain row identity and associated sets. Timer
writes do not end an open set correction. Structural DAO writes only apply in progress and bump the
session revision once per change. The editor is also available before Start on an in-memory preview
draft; closing preview discards it, while Start creates the session from it and starts the clock.
The rest strip remains visible during editing. The finished, pushed and conflicted workout keeps a
scrolling, read-only screen. Session headers omit date and global navigation; selection/preview
retain their navigation.

Preview prepares optional 20, 30 and 45 minute estimates from a local snapshot
(task 058). Preparation runs off the main thread and can
only attach choices to the unchanged draft. task 061
checks each estimate independently before selection. Minutes must fit the
supported budget, counts must fit the original rows and the opener retains
at least two sets when available. Full restores the original rows.
Each time option only removes rows or reduces planned set counts. Manual edits
retire all choices. Start persists the visible prescription through the existing
session path. The preview owns its program version and workout key through
all edits (task 059). Changing the active version
closes the preview and prompts the user to reopen it. A delayed preview Start
cannot fall back to starting the full workout. Started sessions keep their
saved prescription across reference refreshes.

The app shell ([navigation decisions](decisions/navigation.md)) has
Home, History and Progress bottom destinations with independent saveable detail stacks.
Settings opens from the originating page; detail Back returns to that origin. Reselecting
a tab returns to its root. History has independent Workouts/Exercises list positions
and a saveable exercise search. The focused logger/finish summary hides the bar; Back
preserves the current session and unsaved input, with Resume/summary access from Home.
Workout preview retains bottom navigation and its separate Start action. The bar hides
while the keyboard is open, and outer insets are consumed before nested screen scaffolds.

Home (task 043) shows the suggested workout with its count, first exercise, and direct
Preview and Start actions. The Other workouts sheet offers those actions for each workout;
there is no persistent alternate selection. A current session replaces the suggestion with
its title, status and logger action. Coach notes sit directly below the card, followed by
conditional check-in and training attention rows. The check-in row opens Progress → Body
with Add check-in, and the training row opens Progress. Preview does not start a workout.
The Home header has a labeled Settings icon, no app title.

Progress → Body allows deletion of one pending or synced check-in after confirmation.
Room removes the selected row and queues its ID atomically, so the summary updates
and an offline restart or stale refresh cannot bring the entry back while deletion
is queued. The UI shows pending deletion until sync confirms the request. The
existing bound-account and owner-only server filters remain unchanged. (task 096)

Program versions ([coaching decisions](decisions/coaching.md) 3): the rotation counts sessions
from every cached version with the active program's key, matched by workout key. Publishing a
version needs the owner's approval of the exact change.

[Verified coaching reads](tasks/081-live-continuity.md) check paged workout rows against
independent inventories before generating the Health view. Private automation
uses a transient directory per read. Health retains follow-up decisions alongside
briefs and compares evidence at review time. A return to prescribed sets (task 084)
after extra sets can prompt review separately from equal-work comparisons.
The blind assessment (task 085) applies Health's operating
principles before seeing the draft. Its advice feeds the critique, not the
publisher. Changed principles invalidate an in-flight assessment, but do not
trigger another review on their own. No new Android storage or authority.

Live Health briefs use this same notes path ([coaching decisions](decisions/coaching.md) 2, 4):
a scheduled laptop check compares upload metadata with its watermark and reviews on a
change or when the weekly review is due; the database's empty per-session broadcast is no longer used. Health rechecks the
export before publication.

Coach notes ([coaching decisions](decisions/coaching.md) 2): coach tools publish
append-only briefs with `scripts/repknot publish-notes`; each refresh caches only the newest one
(Room `coach_notes`, replaced wholesale; a fetch failure never blocks uploads). Home shows it in a
tappable card under the workout card (task 044). Home shows the first unfinished cue for the
current or suggested workout, falling back to the first unfinished general cue. The full-screen
brief lists today's items first, then general and other workouts without section headings.
Opening it records the seen brief ID. Checkmarks retain device-local done state and move
completed notes below a divider. Unchecking restores the note to its priority group. Returning
Home reflects the new cue.
Task 035: completed notes are hidden in the logger and preview; the
logger shows them in the exercise sheet only (task 106), and preview shows a one-line marker.

History is read-only and reactive to session/exercise/set changes, loading consistent
Room snapshots through a ViewModel. It includes finished, pushed and conflicted records,
including phone-only, light and empty completed sessions, while excluding active drafts.
The exercise directory groups recorded sets by exercise ID. Shared exercise history
preserves existing Progress conclusions and best markers, with compact per-session
performance rows including older unit variations and partial imports. Full notes and
per-set detail are available in the linked workout detail rather than repeated in the
exercise list (owner follow-up to task 030).
Imported (Airtable, `source = import`) workouts display without their session/exercise/set
notes and without the date prefix in titles; the records are unchanged. Screens have no
visible Back buttons: system Back pops each tab's stack (owner preference).
Session detail links and exercise links use stable IDs. Browsing never changes upload
intent or opens arbitrary historical records for editing; the exception is a workout in sync
conflict, whose detail offers Keep mine and Take theirs, reached from Home's own row once the
workout is no longer open in the logger (task 102). Copy workout writes the displayed
workout as plain text to the device clipboard, without updating sync state or including
hidden import notes.

Workout timing (task 027): sessions record `startedAt`/`finishedAt` and sets `loggedAt`
(phone millis, server `timestamptz`; writers that omit them keep stored values). The logger
shows a rest timer derived from the newest `loggedAt` (every Log restarts it, hidden
after 15 min) with a 2:00/3:00 target from the program's `rest_s_max`, overridable per
exercise on the device; it vibrates once at the target while the app is in the foreground.
A tap replaces earlier overrides for that exercise, and the one saved target applies on
every day of that exercise, planned or unplanned (task 099). When the logger observes an
active program that prescribes the exercise but no longer uses the program rest the target
replaced, it retires that override permanently. An unchanged prescription keeps the setting,
and a target saved on an unplanned day is never retired by the program.
Task 088 records the effective target and included extra seconds
on the initiating set. Default changes, extension and undo affect only the unique current set;
ordinary set edits keep its settings. The fields travel with explicit workout upload, never
by themselves. Missing values stay unknown. Neither a target nor the time
between log taps measures rest.
The logger's values are typed in dialogs, so no keyboard covers it; the editor keeps the rest
strip with progress (task 035).

Check-in reminder (task 039): an exact alarm posts a notification Mon/Wed/Fri at 08:00 local
time unless a check-in dated today exists (a check-in saved today clears it); the tap opens
Progress → Body with Add check-in. Rescheduled on firing, app start, boot, app update and
clock changes. Rest alerts clear only their own (tagged) notifications.
Finish means finish (task 095, 2026-12-18, supersedes task 028's Upload tap): confirming
Finish runs `SessionDao.finishAndRequestUpload` (one write: finished, finish time kept,
upload requested) and then starts the push outside the workout's action lock, so Done never
waits for the network (task 097); offline, the existing retries push it later. A finished
workout is read-only (no set input, set edits or note edits) and has no in-app correction.
Upload state sits under the title; the bottom offers only Done. A failed upload is
classified by `uploadFailure` (data): offline, timeouts and temporary server errors (408,
429, 5xx) keep "uploads when online"; a sign-in
problem, a server refusal or another error says "Not uploaded" and why. Home keeps a row
for finished workouts still waiting to upload (with that reason) until they upload; tapping
it retries. The reason comes from the shared sync, so automatic retries set and clear it too
(task 103). A start while an upload runs makes that upload run once more when it ends. Legacy finished workouts
without an upload request keep an Upload button. Show remaining exercises lists exercises
with fewer logged sets than planned (unplanned ones until their first set).

Rest alert sound (task 094 side request, 2026-12-17): the end-of-rest notification channel
`rest_alert_chime` plays a short rising chime (`res/raw/rest_chime.ogg`, generated in-house)
as a notification sound with the existing vibration, so music only dips; silent mode mutes it.

Workout preview compares the prescription and previous performance in compact columns,
with a fixed Start action above the navigation inset. Target suggestions are no longer
displayed in preview or session UI; previous values and per-set comparisons remain.

Dependencies: `app → domain`, `app → data → domain`. Domain is pure Kotlin/JVM.
App owns Compose, ViewModels, navigation, and wiring. Data will own Room, Supabase,
and sync. Repositories separate UI from storage; no direct DAO/network calls in UI.
`scripts/check-ui-storage` enforces the storage half for screen files (`app/ui/`); ViewModels
currently take DAOs directly and are not covered.
Domain holds pure rules (`todaysWorkout`, `prefill`, set value validation). Data owns Room
(`WorkoutDatabase`, exported schema in `android/data/schemas/`): sessions → session
exercises → sets, plus a read-only cache of exercises and programs replaced wholesale on
each refresh. Manual DI via
`RepknotApplication`. `CloudAccount` (data) talks to Supabase with the publishable key
and the signed-in user's session; RLS restricts every table to its owner. Schema lives in
`supabase/migrations`, tests in `supabase/tests`.

## Rules for the first logging slice

- Previous values are suggestions, never completed sets.
- Session prescription snapshots remain independent of later program edits.
- Session substitutions do not mutate the program.
- Room is the local read source; Supabase is the canonical shared store. Sessions are
  refreshed transactionally after a complete fetch. Workouts and check-ins use ordered,
  exact-count pages, rechecking multi-page snapshots. Embedded exercise and set counts
  must match before adoption. Failed reads leave the affected cache intact. Local drafts
  and pending edits are retained. Server and phone share the ADR 002 shape (sessions → session exercises →
  sets, exercises referenced by uuid on push). Programs and exercises are read-only on
  the phone and refreshed before sessions. Confirming Finish requests the upload
  (task 095; [sync decisions](decisions/sync-and-data.md) 4). While it runs, the status under
  the title shows `SessionSync.step` (account, reference, history, check-ins, workouts) with a
  animated wavy step bar (tasks 041 and 043). The editor's rest strip uses the same custom
indicator; it and the timer button's wave respect system animation duration settings. History includes
  those local completed records. Refresh still downloads independently.
- Check-ins: the phone caches the server's check-ins (replaced on refresh) and keeps
  phone-added ones `pending`; saving one requests a sync, which upserts every pending row by
  its phone id and then marks it uploaded (failed pushes retry on later syncs). A check-in
  can be deleted while pending. Room 12 removes the local measurement and queues only its ID
  atomically. Refresh filters those IDs, retries deletion with the bound account, and discards
  a stale fetch if a local deletion intervened. Only confirmed requests retire queued IDs.
  Sessions carry a `light` flag excluded from
  progress statuses.
- Progress (domain `Progress.kt`, `Body.kt`) is computed on the phone from the local cache,
  so it works offline and includes unuploaded workouts; see task 019 for the rules. Broad dips
  (task 037) resolve when their exercises recover; Progress shows at most one dip card: neutral
  for a lone recent dip (≤ 10 days), red for a persisting dip, 2 dips in the last 8 sessions, or a
  dip while losing > 1 %/week; nothing older than 21 days. History tags every dip session.
  Body trends (2026-11-18): the shown rate and goal estimate use up to 12 weeks of check-ins,
  averaged per calendar week, with a Theil–Sen slope (needs 3 different weeks over 2+ weeks), so
  a busy or bloated week cannot swing it. The 4-week least-squares rate is kept for the
  "last 4 weeks" line and for the too-fast checks (verdict and dip alert), which should react quickly.
- Persist edits and pending sync together, retain stable IDs, and handle retries without duplicates.
- Upload acknowledgements must not discard newer local edits, and no writer (Android,
  web, ChatGPT, CLI) may silently overwrite another's change. Revision rules are in the
  [sync decisions](decisions/sync-and-data.md). Session revisions govern sync; individual sets do not have sync revisions.
- Imports retain source IDs and ambiguous raw values.

Why the sync model and data model are shaped this way: [sync and data decisions](decisions/sync-and-data.md).

## Offline completion feedback

Task 057 shows a collapsible local review
under the workout header after Finish, including before upload. The ViewModel
observes session changes while the review is displayed and reads the archive
transactionally off the main thread. The training date anchors the comparison.
The session subset and seven-day trend use the latest eligible result per
exercise against its previous comparable exposure within 28 days. Matches must be
less than 14 days apart. Eligibility counts require at least one complete exercise,
without discarding timing for partial sessions. Home checks the latest nonfuture
completion for disputes before showing an older comparison. A match
requires the same position, unit, mode, top load and number of top sets.
Details use the existing exposure formatter.
This path needs no coaching account, model response or upload.

## Health and Repknot

The [coaching decisions](decisions/coaching.md) name Health as the single private
coaching workspace. Its `./refresh` calls `scripts/coach-export` for a compact
read-only snapshot. Health owns coaching instructions, rationale and retained
reviews. Health separates
interactive coaching from automatic brief instructions. Current coaching conclusions
stay in Health and inform both modes without granting publication rights. Repknot
owns workout records, offline operation and local validation.
The planned integration derives validation evidence from the same refresh
before identifiers are removed. It does not mirror Health's files to the phone
or turn the replay database into personal memory. Existing brief publication
is separate from read-only prepared findings.

Task 068 isolates the shared compact mapper in
`scripts/coach-sessions.ts`. The offline `scripts/coach-eval/refresh.ts` replay
checks a synthetic batch against independent before/after session inventories
and nested counts, then passes an allowlisted view to the laptop evidence tests.
The private verified export includes temporary validation IDs only. A separate
`workout_history.json` contains archived prescriptions, replacement slugs, relative
set log times and optional timer settings without changing compact session fingerprints.
Health compares the latest workout with its previous non-light occurrence in the same
program family, separately from strict performance and follow-up matching.

task 069 simulates a locked refresh in temporary
storage. A generation marker and transient hashes protect the assessment
reader, not ordinary readers of the live export. task 070
replays an assessment with host-selected guidance and numbered observations.
The host accepts silence or one selection, rechecks context and revisions,
and creates the v1 frame itself. Neither simulation invokes a real provider.
Run both with `python3 -B -m unittest discover -s scripts/coach-eval` (requires Deno).

## Offline coaching evaluation

Task 052 adds a pure domain replay in
`WeeklyReview.kt`. It compares the latest eligible exposure from the last seven
calendar days with the prior and earliest comparable entries in a 28-day window.
The result carries source exposures and exclusion reasons. It uses the Progress
comparison rules with additional eligibility checks. Task 057 consumes it locally.

Task 053 adds a test-only JVM projection
(`:domain:coachCases`) and standalone evaluation under `scripts/coach-eval/`.
The latter checks fixed synthetic evidence and closed choices before comparing
independent assessments. Only an explicit trial invokes local adapters. There
is no connection to the app's runtime, live export or publication commands.

Task 054 exercises a disposable SQLite
workspace with versioned source references. Corrections invalidate dependent
content atomically. The fresh-session handoff uses current JSON records only.
This is a synthetic evaluation, with no production memory store selected.

Task 055 replays workouts, weekly reviews and
follow-ups in that workspace with an injected clock. Input invalidation removes
dependent jobs. Lease attempts reject stale completions. A weekly marker models
deduplication only. No background worker or notification is installed.

Task 056 adds a read-only receiver in data.
A versioned compact JSON proposal can select one exercise finding reproduced
by the local weekly review. It cannot supply text, approve changes or execute
actions. See [coaching decisions](decisions/coaching.md) 5 for the planned sync
boundary. `coachSnapshot` projects a transactional session archive into local
review facts. A separate digest over the training day and sorted server IDs
and revisions binds the whole comparison window. Pending completions can
inform local feedback but suppress remote results.

Task 072 tests a single-process `CoachReceiver`.
It reloads slots under one lock and replaces a synced file atomically before
returning an acknowledgment. Only explicit registration opens a request.
Callers must supply fresh access, reconcile changes, revoke all on sign-out or
disable, and restart offline expiry at launch, registration and clock changes.
A storage failure must block display until reconciliation succeeds. The injected
073 fetch runs outside the lock, checks the
inbox row against the registered request and rechecks access after suspension.
Only an explicit matching withdrawal revokes a result on the remote side. No runtime
wiring, backend deployment or Room changes yet.

Task 066 independently derives the eligible
v1 findings in `scripts/coach-eval/evidence.py`. The offline replay takes one
owner's complete uploaded window, training day and request. It verifies the
revision digest before returning exercise, unit, signal and ordered session IDs.
The synthetic fixture is shared with Android, not a live reader. The caller
must establish ownership and snapshot completeness; a digest authenticates
neither. Keep this projection aligned with `weeklyReview` and `compare`.

task 071 runs the actual migrations and workout
RPCs in disposable local PostgreSQL. Synthetic subjects exercise row policies,
independent inventories and the 068–070 projections. A test-only mailbox
stores immutable requests, exact result text and separate terminal withdrawals.
The receiver and database tests share a frame. task 075
uses Supabase Auth's own user schema and subject function instead of the SQL
shim. PostgREST checks signed access tokens inside a disposable loopback network.
The Python client compares HTTP responses with the receiver fixtures, replacing
only the generated owner ID. task 076 lets
an isolated Android data test APK reach those services through temporary host
loopback listeners. Only this APK allows cleartext to the emulator host alias.
It reconstructs local evidence from synthetic upload responses before accepting
a finding. No production migration or live account.

task 077 wires that path only into the `coachLab` build
with its own application ID and private storage. The synthetic emulator signs
up through a loopback gateway. Its ordinary `SessionSync` binds the account
and populates Room. A separate observer checks that binding and the local
archive before and after a mailbox fetch. A daily UTC ticket with a fixed
synthetic workout and request ID is a lab convention, not a live request
protocol. Home renders local evidence only, and can dismiss it or sign out.
The app does not push a session to get advice. Ordinary debug and release
builds have empty lab hooks and no lab network policy or prepared-result card.

task 078 adds a separate on-demand local comparison
on Home in debuggable builds. It requires the signed-in user to match the
existing device binding. The dialog observes Room invalidations only while open
and started. It uses a transactional local snapshot and the existing weekly
comparison ending on the latest nonfuture completed training day, including
offline finishes. It suppresses disputed history, shows the comparison sets and
does not store or send the review. There is no hosted mailbox or model call.

Task 060 shows one local rep comparison before
the first logged set. It compares the two latest matching sessions only when
load, unit and set counts agree. Task 064 keeps
disputed sessions and exercises with omitted sets in history but blocks the
comparison if either selected exposure is affected. It never substitutes an
older match. Active exercise notes take precedence.
The logger shows this cue in the exercise sheet (task 106). No session write,
target adjustment or provider call is involved.

Task 106 removed Quick input (tasks 062 and 065 added it). Feedback and questions go in workout
and exercise notes, which upload with the workout. Files it saved on a phone stay in app private
storage; nothing reads, migrates or deletes them.

Task 063 lets the user add 30 seconds once
to the selected exercise's current rest or undo before the original deadline.
The action requires an unambiguous latest set and a matching target. The
device retains the applied identity across restart and revalidates against
the session. The timer and alerts use the same derived target. A new set or
base target invalidates the extension. The normal target toggle still works
from the saved default. No pending action is stored.

Task 065 adds optional dictation, offered under the exercise note field. On Android 12+ use only
the platform on-device recognizer when available. Request microphone access explicitly; granting it
does not start listening. Each press has a disposable recognizer. Only its final result may append
to the current note draft, up to 500 characters (typing is not limited). Cancel on background or
when the field closes and ignore late callbacks. No audio is stored by the app. No generic
recognizer, remote fallback, automatic save or command interpretation.

## Intentional deferrals

Local verification only. No CI or custom command guards. Supabase schema, sign-in,
and access policies come with the first logging slice. Use synthetic dev data;
review access control and recovery before importing real health records. Record any
actual temporary policy relaxation here when introduced.

- Push receipts are writable only through the owner-scoped `push_session` function;
  clients can read their own receipts but cannot write them. The function runs with
  definer privileges and explicitly scopes parent access to `auth.uid()`.
  Re-evaluate connector privileges before using real health data.
- Supabase CLI is logged in (`supabase login`) with an account-wide token while dev is the
  only project. Before creating a prod project: log out and use `--db-url`, or keep prod in
  a separate account.
- Room migrations: from v4 the phone holds real workouts. v4→v5 (session `light`),
  v5→v6 (check-ins), v6→v7 (timing), v7→v8 (upload intent), v8→v9 (session source), v9→v10 (coach notes) and v10→v11 (rest targets) and v11→v12 (check-in deletion queue) are explicit migrations tested by `MigrationTest`; every later schema
  change needs one. Only the synthetic v1–v3 databases may still be reset.
- Server: the project holds real training history ([sync and data decisions](decisions/sync-and-data.md) 1).
  Migrations must preserve data; the 2026-11-01 drop-and-recreate was the last destructive one.
