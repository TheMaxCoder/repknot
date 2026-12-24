# Verification: which check proves what

Read this before writing a task file, before checking a UI, data or sync change, and when
triaging a review. **Catch each mistake at the cheapest step that can really see it.**

| Step | Question it answers | How |
|---|---|---|
| 1. Compiler, lint, module rules | Is this allowed at all? | `scripts/check` |
| 2. Logic tests | Is the value or decision right? | JVM tests in `domain`, `data`, `app` (`scripts/check`) |
| 3. Screen tests without a device | Is a right value drawn right? | None yet (trial planned after task 107); use step 4 |
| 4. Emulator | Do the real parts work together? | A flow in `e2e/`, `scripts/witness`, or Room device tests |
| 5. Fresh reviewer | What did nobody think of? | `scripts/change-review` |
| 6. The owner, on the phone | Is it good? | A question for the owner: feel, looks, use in the gym |

Four questions for each risk:
1. What could go wrong?
2. What is the lowest step that can see it? A test cannot prove something it fakes: a faked
   database does not test saving, and a restored state passed in by hand does not test a restart.
3. How bad is it? One check is enough for spacing. Anything that can lose or duplicate a workout
   gets a check at every step that can see part of it.
4. Who found it last time? If that was a reviewer or the owner, it moves to a lower step.

## Before building: the task's risks
Every task file from 107 on has a `## Risks` table with 1–6 rows; `scripts/check-docs` checks its
shape, the change review questions its content. Three real risks beat six copied ones.

```text
## Risks
| What could go wrong | Harm | Step | Check |
|---|---|---|---|
| The rest target follows the exercise on screen | wrong rest saved | 2 | `RestTargetTest`: rest A, switch to B, target stays A's |
| A logged set is gone after Android kills the app | lost data | 2, 4 | `e2e/logged-set-survives-kill.yaml` |
| The strip hides behind the navigation buttons | cosmetic | 4 | Log a set, open Notes, switch to button navigation: the strip ends above the buttons |
```

- One line per risk; a step 4 row names its `e2e/` flow, or is a sentence that is true or false on a
  screen and says how to get there. `scripts/witness <task file>` runs those sentences.
- A task that cannot break anything a user sees or keeps: `None: <why>` instead of the table.

## While building: which command
Boot the emulator only when a change can break something on a device; say which case applied under
`Verified:` / `Not verified:`.
- Docs, scripts, `domain`, `data` logic with JVM tests: `scripts/check` only.
- Room schema, migrations, DAOs: also `ANDROID_SERIAL=emulator-5554 ./gradlew
  :data:connectedDebugAndroidTest` after `scripts/init`.
- UI, navigation, notifications, manifest, permissions: get steps 1–2 green first, then run only
  the flows for the journeys you touched (`scripts/e2e e2e/<flow>.yaml …`) and `scripts/witness` for
  the touched screens. Add or fix a flow when a journey changes.
- After a failed run, `scripts/e2e --failed` reruns only the failures; evidence counts per flow,
  so never repeat the passes.

### The full suite
About 13 minutes on the one emulator, so it runs once per batch, last (owner decision, 2026-12-24):
1. Build; run the touched flows, and the flow of every feature the reviewer should mark as proven.
2. `scripts/change-review`, a look at the changed screens, all fixes, the review of the fixes.
3. `scripts/e2e --final`, with a time limit of at least 30 minutes: a killed run records nothing.
4. `scripts/install-phone`, or ask the owner to push. The same run covers both.

- `--final` runs every flow without a clean pass on this exact app code, so a repeat on tested code
  does nothing. A pass counts until a later commit changes `android/` or `e2e/`; docs and scripts do not.
- A flow fails by chance: `--final` again reruns only that one. It fails for a real bug: fix it, review the
  fix, then `--final` runs everything again.
- Workers never run it: the lead still has fixes to make after them.

### Looking at screens: `scripts/witness`
A cheap model taps through the app and reports pass, fail or unsure per check, with a screenshot.
Leads and workers use it instead of driving the emulator and reading screenshots themselves.
- Open every fail and unsure, and the one pass it names as a spot check. A pass that turns out wrong
  is a steering-log entry.
- Do it yourself only to debug step by step, or to judge a new design against its mock-up.
- It is not evidence for `docs/features.json`; a check worth repeating becomes an e2e flow.
- It waits while another run uses the emulator. It never uploads or signs out unless given `--allow`.

### Small review fixes
When the full suite has already passed on the batch and a small fix comes after it, running only the affected
flows is enough for a push (owner decision, 2026-12-24). A batch that never had its full run gets no exception.
A fix is small when it:
- changes how one screen looks or behaves, in that screen's own files, and
- touches no saving, sync, database, navigation, theme, timer or other code that another screen uses.

If in doubt, it is not small: run `scripts/e2e --final` before the push. List the flows you ran under `Verified:` and the skipped
suite under `Not verified:`. The full suite still runs before any install on the owner's phone.

## After a review: learn from each finding
In the report's Triage, every finding gets a `Prevent:` line: the test or check that now catches it at
the lowest step that can, or `one-off` and why. `scripts/check-docs` counts them.

Add an entry to the [steering log](steering-log.md) when a mistake or bug happens a second time, reaches
the owner's phone, or shows a gap in these rules. Prefer the strongest practical fix: make the
mistake impossible, then a compiler or build rule, then a script or lint, then a test, then words. If
a logged mistake returns, words were not enough: move it up, or say why it cannot move.
An entry says `Fires: not yet` until the new check has been seen failing; `scripts/review-due` lists those.

## Who may change what

| Change | Who |
|---|---|
| Add a test for a bug | Any agent |
| Add a rule or a steering-log entry | The lead; workers and reviewers suggest it in their report |
| Add a check that can fail a build | The lead, after replaying it on recent commits |
| Loosen or remove a check, or this page's rules | The owner |
