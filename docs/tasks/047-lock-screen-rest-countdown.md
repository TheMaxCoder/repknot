# 047 — Rest countdown on the lock screen

Status: done · starting commit `f65e446` (045 landed)

## Outcome
While a rest is running, an ongoing notification shows the rest countdown with a **wavy
progress bar** (shape like the in-app `WavyLinearProgress`, but static: the bar fills, the wave
does not move) on the lock screen and in the shade, like a music player's progress bar. It
shows only the countdown: "Rest · {exercise}" label, a self-ticking `m:ss` countdown, the bar.
It disappears when the rest target is reached (the existing `RestAlert` then fires as today),
when a new set is logged (it restarts for the new rest), or when the workout ends/discards.

Owner decisions (2026-11-28): rest countdown only (no weight/next set); wavy look; lead chose a
static wave over a MediaSession "player" (that would sit beside the owner's music on the lock
screen with play/pause controls) and over a flat system bar.

## Design
- `RestCountdownService` (new, `android/app/src/main/java/com/repknot/app/RestCountdown.kt`):
  foreground service, `foregroundServiceType="specialUse"` with
  `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Rest countdown between sets"/>`.
  Manifest: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`. Not exported.
  A foreground service is required: once the screen locks the activity stops and the cached
  process can be frozen, so a plain notification's bar would stall.
- `object RestCountdown { fun start(context, startMillis, endMillis, exerciseName); fun stop(context) }`.
  `start` skips when notifications are disabled or `endMillis <= now`; otherwise
  `startForegroundService` with extras (a running service just takes the new values). Wrap the
  start in `runCatching` and ignore `ForegroundServiceStartNotAllowedException` (log only).
  `stop` stops the service (`STOP_FOREGROUND_REMOVE`).
- Service ticks once per second (main-thread `Handler` or a service coroutine scope), re-posts
  the notification with the new bar level, and stops itself at `endMillis`.
- Notification: new channel id `rest_countdown`, `IMPORTANCE_DEFAULT`, no sound, no vibration,
  no badge; `setOngoing(true)`, `setOnlyAlertOnce(true)`, `VISIBILITY_PUBLIC`,
  `CATEGORY_PROGRESS`, small icon `ic_notification`, content intent = open `MainActivity` with the
  same flags as `RestAlert`. Style `Notification.DecoratedCustomViewStyle()` with
  `setCustomContentView(RemoteViews(R.layout.notification_rest_countdown))`.
- Layout `res/layout/notification_rest_countdown.xml`: a row with the label (TextView, notification
  title text appearance, single line, ellipsize end) and a `Chronometer` counting down
  (`RemoteViews.setChronometer(id, SystemClock.elapsedRealtime() + (end - now), null, true)` +
  `setChronometerCountDown(id, true)`); below, a horizontal `ProgressBar` (max 1000, ~12dp high,
  full width) with `android:progressDrawable="@drawable/rest_wave_progress"`.
- `res/drawable/rest_wave_progress.xml`: `layer-list` with `@android:id/background` = flat rounded
  track line (thin, vertically centered) and `@android:id/progress` = `<clip>` of a vector
  sine wave (≈10 periods across, round caps, stroke ≈3dp in a 12dp-high viewport). Colors from
  `@color/rest_wave` / `@color/rest_wave_track`: `values-v31` = `@android:color/system_accent1_400`
  and the same at ~30 % alpha (e.g. `system_accent1_400` via a color-state-list with `android:alpha`);
  `values` fallback `#8AB4F8` / `#4D8AB4F8`.
- Bar level: pure function `restCountdownLevel(nowMillis, startMillis, endMillis): Int` in
  `WorkoutTiming.kt` → `0..1000`, clamped, `1000` when `endMillis <= startMillis`.
- Wiring: in `WorkoutScreen.kt`'s existing rest-alert `LaunchedEffect`, call
  `RestCountdown.start(context, alert.atMillis - alert.targetS * 1000L, alert.atMillis, alert.exerciseName)`
  next to `RestAlert.schedule`, and `RestCountdown.stop(context)` next to `RestAlert.cancel`.

## Scope
Modify/create: `AndroidManifest.xml`, `RestCountdown.kt` (new), `WorkoutTiming.kt` (level helper),
`ui/WorkoutScreen.kt` (two calls only), `res/layout/notification_rest_countdown.xml`,
`res/drawable/rest_wave_progress.xml` (+ the wave vector if separate), `res/values*/colors.xml`,
`res/values/strings.xml` (channel name/description, "Rest · %1$s" label), app JVM tests.
Out of scope (do not modify): `RestAlert.kt` and its channels, `ui/WavyProgress.kt`, in-app rest
strip, check-in reminder, any MediaSession/media API, sync and data modules.

## Acceptance
- JVM tests for `restCountdownLevel`: before start → 0, midpoint → 500, after end → 1000,
  `end <= start` → 1000.
- `scripts/check --offline` passes (lint included: no new warnings for the service type).
- Lead device check (emulator test2, API 36): log a set, lock the screen → notification on the
  lock screen with label, ticking countdown, wavy bar advancing; at target it disappears and the
  existing alert fires; logging another set restarts it; finishing the workout removes it;
  music-style media card unaffected. Screenshot cropped to the notification.

## Plan and progress
- Done: implement the countdown service, notification resources, timing helper, and wiring; JVM tests added.
- Pending: lead verifies the device acceptance and installs on the owner's phone.

## Verification
- Worker: `scripts/check --offline` passed (debug build, lint, JVM tests); `git diff --check` passed. No countdown/service lint warnings remain; existing unrelated lint warnings remain.
- Lead: device check above; then install on the owner's phone (not yet run).

## Review flags
New permissions (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`) and a foreground service.

## Decisions and discoveries
- Review: new foreground-service permissions and special-use service require scrutiny.
- The vector's intrinsic width is 200dp to avoid Android lint's vector-size warning; its viewport retains ten wave periods.

## Handoff
- Next: lead reviews the foreground service and permissions, then performs the synthetic API 36 lock-screen checks in Acceptance, including a cropped screenshot; install on the owner's phone afterward. Visual appearance and service behavior on device remain unverified.

## Lead review (2026-11-28)
- Fix by lead: stopping a service started with `startForegroundService` before it calls
  `startForeground` crashes the app, so `RestCountdown.stop` now defers to the service while a
  start is pending (`pendingStarts`/`stopRequested`, main thread only).
- `scripts/check --offline` passed after the fix.
- Emulator (test2, API 36): logging a set starts the foreground service; the notification shows
  "Rest · {exercise}", a ticking countdown and the wavy bar in the shade and on the lock screen;
  with the screen off for 45 s the bar kept advancing; at the target the service stopped and the
  existing rest alert was posted; logging another set restarted it; deleting that set stopped it
  without a crash. Emulator keyguard was enabled for the check and restored afterwards.
- Known nit: the system Chronometer shows `02:21` (leading zero) where the app shows `2:21`.
- Not verified: owner phone with music playing, a mirrored watch.
- Owner phone bug (2026-11-28): after deleting a workout the countdown kept running. The
  service had stopped, but a notification update posted just before `stopForeground` landed
  after it (the system delays posts briefly), leaving an orphan without the foreground flag whose
  system chronometer kept counting. Fix: every update expires at the rest end
  (`setTimeoutAfter`), stop paths cancel the notification now and again 1.5 s later unless a new
  rest is running, and the last second before the target sends no update. Emulator: discard
  during a rest removed the notification within 1 s. The race itself is timing-dependent and was
  not reproduced on demand; reinstalling cleared the orphan on the owner phone.
