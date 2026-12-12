# 058 — Time-budget preview

Status: done · starting commit 092f72a94232309b54efa8f76dee110ea65b121d

## Outcome and plan
Part of [051](051-portable-coach.md), M5, under ADR 010. Offer a session-only
shorter workout before Start. Keep order, rest and prescription details, expose
uncertainty, allow Edit and undo. Never change logged work or the program.

1. Project recent workload and timing samples from synthetic local snapshots.
2. Replay a deterministic choice against full and insufficient budgets. Preserve
   the opener, prefer work absent from upcoming sessions and less recently logged.
3. Integrate into preview, verify offline on the synthetic emulator and record checks.

## Delegated step 1 only
Implement exactly one pure projection and its JVM tests. Create only
android/app/src/main/java/com/repknot/app/BudgetHistory.kt and the corresponding
src/test/java/com/repknot/app/BudgetHistoryTest.kt (follow existing test layout).
Use SessionSnapshot from data/SessionStore.kt, java.time.LocalDate.
Define internal data class BudgetHistory(val recentSets: Map<String, Int>,
val intervalsS: Map<String, List<Int>>) and internal fun budgetHistory(
snapshots: List<SessionSnapshot>, today: LocalDate): BudgetHistory.
Include only finished or pushed snapshots dated today through today minus 27
calendar days inclusive, skip bad dates. Count logged sets by actual exerciseId
for the latest seven dates inclusive, even light and untimed. Ignore orphan sets.
For timings sort each session's logs by loggedAt, skip whole session for timing
if any timestamp missing or duplicated. For adjacent logs on the very same
sessionExerciseId take elapsed seconds truncated, keep 45..600 inclusive,
group by actual exerciseId. Never bridge across exercises or sessions. No rest
subtraction. Test boundaries, interleaving, unordered logs, unknowns, invalid
dates/statuses, light sessions and repeat exercises. Synthetic inputs only.
Run cd android && ./gradlew :app:testDebugUnitTest --tests '*BudgetHistoryTest'.
Report results, no commit. Out of scope for worker: all other steps, files,
design choices, docs, device, network. Do not read private-data or .env.

## Decisions, verification and handoff
Use true log times since domain history only retains the date. Pending replay,
scripts/check and device checks. Next implement projection then planning.

Steps 1–2 implemented. Use at least three intervals per exercise for a median
floor. Allow five minutes for preparation, a minute per transition and a minute
plus configured rest per set. These are provisional assumptions for replay,
not measured overhead. Reserve up to two opening sets, then pairs prioritizing
exercises outside the next two workouts and fewer sets logged over seven days.
Allocate spare time in rounds. Skip infeasible budgets. Seven projection tests
and four domain tests cover boundaries and an exhaustive synthetic budget sweep.

Verified steps 1–2 with scripts/check and python3 -B -m unittest discover -s
scripts/coach-eval (19 passed). Next wire the preview and test on device.

## Preview integration after 6a5c487
Offer feasible presets (20, 30 and 45 minutes) beside Full. Preparing choices
is optional and does not hold the action lock. The result can only attach to
the original draft by identity. Rebuild each choice from that draft, reindex
surviving rows, clear options after structural edits and use the existing
Start path. No active session input, program mutation or remote call.

Reviewed the timing projection and tests. scripts/check passed with the new
draft tests. Checked Full and two shorter estimates visually in airplane
mode with no active default network on the synthetic emulator. Limited
history is labeled. Presets and timing constants need pilot calibration.

scripts/init installed the debug build. scripts/e2e --no-install passed all
five flows on the working tree offline, including selecting a shorter workout,
opening Edit, starting, logging and restarting with the reduced target intact.
Also manually removed an exercise in the shortened preview and verified the
edited list kept its reduced targets and retired the options. Restored network
settings and ran scripts/init --stop. No physical phone, real history, upload
or cross-version refresh tested. F019 awaits independent review. No unfinished
changes for 058. Next see [051](051-portable-coach.md) for M5 reconnect checks.
