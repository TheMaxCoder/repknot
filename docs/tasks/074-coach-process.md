# 074 — Android receiver process recovery

Status: done · Start: `6dae05c` · [051](051-portable-coach.md) M4 · [ADR 011](../decisions/011-coach-delivery.md)

Outcome: demonstrate that a synthetic receipt survives a new Android test process, and that dismissal and sign-out remain terminal after another restart. Test package only, no main app, network integration, real account or retained data changes.

Plan: write a phased data instrumentation test using private storage; run it in separate instrumentation processes on the synthetic emulator. Run `scripts/check --offline` and portable replay tests. Stop the emulator afterwards.

Verified: `cd android && ./gradlew --offline :data:assembleDebugAndroidTest` passed. Started only the synthetic AVD with `-read-only -no-snapshot -gpu host` rather than launching the app through init. Confirmed host rendering and installed only the data test APK. For each phase in `seed dismiss signout retry`, ran `adb -s emulator-5554 shell am instrument -w -e class com.repknot.data.CoachProcessTest -e coachPhase "$phase" com.repknot.data.test/androidx.test.runner.AndroidJUnitRunner` and force-stopped only `com.repknot.data.test`. After seed, rebooted the disposable emulator and verified the boot ID changed before dismiss. Each phase passed, as did the normal invocation without the phase argument. `scripts/init --stop` stopped the emulator; no emulator remained. `scripts/check --offline` passed and `python3 -B -m unittest discover -s scripts/coach-eval` passed 38 tests.

Review: the isolated APK uses synthetic authorization, clock and replies. The private file survived an Android reboot. Expiry survived clock rollback, dismissal survived another process and sign-out invalidated a pending request. Only test-owned files removed. No physical phone, app or account lifecycle wiring, transport or real upload tested. No main app launch. Handoff: return to [051](051-portable-coach.md); separate approval required before authenticated integration.
