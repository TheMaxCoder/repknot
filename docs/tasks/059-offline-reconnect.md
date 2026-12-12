# 059 — Offline workout and reconnect

Status: in progress · starting commit 54c1b398db600f6b7651c6f5f2205ce996470372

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
