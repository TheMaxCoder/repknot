# 059 — Offline workout and reconnect

Status: done · starting commit 54c1b398db600f6b7651c6f5f2205ce996470372

## Outcome and plan
Continue [051](051-portable-coach.md) M5 under ADR 001, 006 and 010.
Exercise the edited, shortened workout across restart, Finish and reconnect.
Keep prior records and rotation intact. Check stale preview and late results.
Synthetic data only. No publication, real data, backend changes or new sync logic.

## Delegated test only
Create only android/data/src/androidTest/java/com/repknot/data/OfflineReconnectTest.kt.
Use in-memory Room as in SessionStoreTest, no network or device commands.
Exercise existing APIs, no design or production changes. Seed one synthetic
prior ServerSession via replaceCache and capture its sets. Use a two-workout
program with two versions sharing keys. Start an edited, reduced prescription
via startRows and SessionDao.start, log a set via saveSet. Replay the same
server cache while active and again twice after Finish without requesting upload.
Check exact local snapshot survives, historical sets unchanged, no pending push,
no duplicates, rotation unchanged while active then advanced once after Finish
across versions via todaysWorkout and dao.history(). Use distinct calendar dates.
Use synthetic IDs and values. Follow existing test conventions. If behavior
disagrees, report the mismatch and keep assertions. Run only
cd android && ./gradlew :data:assembleDebugAndroidTest
and report. No commit, no changes to docs, no reading .env or private-data.

## Lead verification and handoff
Pending preview version check, offline device flow, scripts/check,
connected data tests and scripts/e2e. Reconnect must keep Upload explicit.

### Test checkpoint
In-memory Room replay passed on the synthetic emulator after scripts/init
with ANDROID_SERIAL=emulator-5554 ./gradlew :data:connectedDebugAndroidTest
from android. The opt-in backend test had no credentials supplied.
New test-only app runner and JUnit use existing catalog versions. Use
`cd android && ./gradlew :app:assembleDebugAndroidTest`, then install
app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk with
`adb -s emulator-5554 install -r` after scripts/init. Run
`adb -s emulator-5554 shell am instrument -w -e class com.repknot.app.PreviewRefreshTest com.repknot.app.test/androidx.test.runner.AndroidJUnitRunner`.
On the unchanged app this failed at the expected assertion that a new
program must retire prior preview rows. Same-key refresh mixed old draft
and new prescription. Next bind the preview to its immutable version, guard
Start and verify the unchanged test. Review version handling and test dependencies.

### Fix after 94aafbf
Store the program version, key and original rows together. Preserve identity
through manual edits, retire obsolete previews with a message, validate
the selected rows and version at Start, and ignore estimates for a closed
or replaced draft. Home Start remains independent of preview rows. This
conservatively discards unstarted edits on a version change. No schema or
sync changes. Review that choice and the late tap guard.

Repeated the same instrumentation command against the fixed debug build.
PreviewRefreshTest passed unchanged. scripts/check passed including four
PreviewDraftTest cases. python3 -B -m unittest discover -s scripts/coach-eval
passed 19 tests. F020 references the JVM guard tests. The full regression
requires the app instrumentation command above because the feature tool
only accepts JVM or Maestro check paths. Both opt-in live integration tests
were skipped by the data suite. No live mailbox integration.

### Device verification and handoff
Verified host graphics. scripts/e2e --no-install passed all five flows on the
installed working tree in airplane mode. Inspected preview, editor, logger
and Home. Separately used the synthetic emulator and UI Automator to select
a shorter workout, remove an exercise, start, log, force-stop and relaunch,
confirm the reduced target and saved set, then Finish. Before reconnecting
checked there were no pending uploads. Compared read-only sessions and
logged_sets rows against baseline and again after restoring a validated
network. Only the expected local session and set appeared. No duplicates
or changed rows on reconnect. The phone-only label persisted. Resumed and
discarded only the synthetic workout just created and verified the original
rows and Home selection returned. Ran scripts/init --stop. No physical device,
remote acknowledgment or live delivery verified. Rotation across versions
and duplicate cache delivery were exercised separately in memory.

No unfinished changes for 059. Next [051](051-portable-coach.md) M5
continues with contextual cues. F020 awaits independent review.
