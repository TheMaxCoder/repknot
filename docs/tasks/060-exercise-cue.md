# 060 — Offline exercise cue

Status: done · starting commit `53f383cf6008da064681ccc3f7943d7b9cc065d4`

## Outcome and delegated implementation

[M5](051-portable-coach.md) adds a single quiet observation inside the active
ExerciseCard before logging. No decisions, prompts or network required.

1. Add a pure domain function and JVM tests using Program.kt types. Take the
   two latest finished sessions containing this exercise id (regardless of unit)
   in the 28 days before current session start. Reject future/conflicting or
   tied evidence, duplicate exercises, light sessions, mismatched units, timed,
   missing or invalid values. Never skip a newer mismatch for an older match.
   Require KG or LB, same positive finite load across all sets both sessions,
   each with the current prescribed count of at least two sets, positive whole
   reps. Reject known incomplete plans. Return earlier and later total reps and
   shared load/unit only for a changed total. No performance or effort inference.
2. In WorkoutViewModel.kt sessionState derive this for an unlogged exercise
   only, skipping light sessions, substitutes and MoveUp targets. Use existing
   history excluding current. In ui/WorkoutScreen.kt show a compact muted line
   e.g. “Last two sessions at 20 kg · 16 → 18 reps” via strings.xml and
   existing formatting. Hide with active exercise coach notes. Accessible
   dismiss action, rememberSaveable for this session exercise across navigation
   away and back, no persistence writes. Leave logger and previous/target intact.
3. Cover positive and suppression branches, unsorted history and boundaries
   in JVM tests. Add a synthetic offline Compose instrumentation check for
   display and dismiss if existing app dependencies allow, otherwise extract
   testable presentation logic and cover with JVM tests. No new dependencies.
   Run cd android && ./gradlew :domain:test :app:testDebugUnitTest.
   Lead handles scripts/check, device and Maestro coverage and docs.

## Out of scope

Only edit described Kotlin, tests and string resources. Do not read .env,
private-data or actual records. No sync, program, rest, load, timer or data
changes, no device commands, no docs, features, commits or further delegation.

## Verification and handoff

Implemented domain comparison and exercise card. Use the preceding 28 training
dates anchored to performedOn at midnight UTC, matching pastSessions. Same-day
history cannot establish order. Require a started session. During development
the exact-boundary case failed with a wall-clock anchor and passed unchanged
with the date anchor. This is coverage for the new cue before its first commit.

Review the conservative same-weight, equal-set and 28-day eligibility rules.
These are product defaults. No recommendation or training effect is inferred.
The history projection already omits unitless sets, so counts refer to mapped
sets. Dismissal is UI state only and can reset after a cold launch.

Verified scripts/check and python3 -B -m unittest discover -s scripts/coach-eval
(19 passed). On the synthetic emulator in airplane mode, added two temporary
matching workouts without upload intent. Inspected the comparison, dismissed,
navigated forward and back, verified the cue stayed dismissed and the session
rows were unchanged, logged a set and discarded the disposable workout.
The existing restart flow also checks dismissal when matching history exists.
No owner phone, provider, remote publication or live sync checks.

All five scripts/e2e flows passed offline on the working tree. Removed only
the temporary fixtures and verified matching before/after digests across
sessions, exercise rows and sets. Next validate preview bounds under 051.
