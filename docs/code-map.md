# Code map

Where the app's code lives, by feature. Read it before editing Kotlin; [architecture](architecture.md)
says what the app does and why. Paths are short: `app/ui/HomeScreen.kt` is
`android/app/src/main/java/com/repknot/app/ui/HomeScreen.kt`; another source set keeps its name
(`app/debug/…`). Tests sit in the same package under `src/test` (JVM) and `src/androidTest` (device:
Room, DAOs, coach transport).

`scripts/check-code-map` (part of `scripts/check`) fails when a source file has no line here, or when
a named file's classes, interfaces or objects change. Write or reread the line, then run
`scripts/check-code-map --confirm <path>`. Keep it to where; one line per file or group.

## App shell
- `app/MainActivity.kt` — activity entry; builds view models, the settings screen and its cloud section
- `app/RepknotApplication.kt` — startup: cloud account and sync refresh wiring
- `app/AppNavigation.kt`, `app/NavigationState.kt` — one back stack over Home, logger takeover, reminder routing, date refresh
- `app/AppSettings.kt` — SharedPreferences: waist goal, coach state, saved rest targets
- `app/ui/SettingsButton.kt` — Settings gear with the signed-out dot
- `app/ui/theme/` — dark theme, wallpaper colors on Android 12+

## Home
- `app/ui/HomeScreen.kt`, `app/ui/HomeCards.kt`, `app/ui/CheckInCard.kt` — Home's layout, cards and check-in dials
- `app/ui/Charts.kt` — trend and top-set charts
- `app/HomeSummary.kt` — what Home's cards say, as data
- `app/HomeState.kt` — week, workout card, done today, main card choice, cloud mark
- `app/HomeDraft.kt` — tapped box and reordered rows before Start; Start's guard
- `domain/WeekPlan.kt` — done, suggested and planned workouts, Monday to Sunday

## Workout logger
- `app/WorkoutViewModel.kt` — workout actions: draft, Start, sets, finish, upload, Done
- `app/ui/WorkoutScreen.kt` — logger routing, rest alert, shared dialogs
- `app/ui/LoggerScreen.kt` — in-progress logger: layout, hold and automatic switch, draft and edit state
- `app/ui/LoggerTop.kt` — the logger's progress line, exercise header and coach note line
- `app/ui/LoggerTableView.kt` — the logger's plan line and set rows
- `app/ui/RestButton.kt` — the logger's button, which is also the rest timer
- `app/ui/LoggerControls.kt` — swipeable weight, reps and RIR row, the typing dialog, Up next and all done
- `app/ui/LoggerSheets.kt` — the logger's exercise sheet and the dialogs behind it and the list
- `app/ui/ExerciseList.kt` — the exercise list that pulls down from the progress line
- `app/ui/LoggerGestures.kt` — pull-down and sideways swipe on the logger's header and table
- `app/ui/theme/LoggerColors.kt` — fixed up, down and overtime tones
- `app/ui/WorkoutEditor.kt` — full-list editor: reorder, add, replace, remove
- `data/ExerciseOrder.kt` — the editor's moves, inserts, removals and substitutions in storage
- `app/CurrentSession.kt` — id of the workout in progress
- `app/ExerciseSelection.kt` — which exercise the logger shows, and when a finished one is held or gives way to the next
- `app/LoggerTable.kt` — the logger's plan line, set rows and exercise summaries as plain data
- `app/LoggerDraft.kt` — logger control values: prefill, stepping, draft comparison; the button's tap guard
- `domain/LoadStep.kt` — weight stepping and the loads used before
- `app/SetInput.kt`, `app/TargetText.kt`, `app/PreviousSummary.kt` — typed load/reps/RIR; next-set target and previous-sets lines
- `app/WorkoutPreviewText.kt` — plan load and dates as text

Rule: Finish is one write that also marks the workout for upload (`SessionStore.kt`); `finishAndPush`
starts the upload and never waits for it.

## Rest timer
- `app/WorkoutTiming.kt` — rest-target resolution, rest and elapsed time
- `app/CurrentRest.kt`, `app/CurrentRestStore.kt` — the current rest extension, kept across restarts; derived from saved overrides, never the display target
- `app/RestCountdown.kt` — ongoing countdown notification and its service
- `app/RestAlert.kt` — end-of-rest alarm and chime; a changed channel setting needs a new channel id
- `app/ui/WavyProgress.kt` — wavy bar for rest and upload
- `app/debug/DebugRestAlertReceiver.kt` — debug-only adb hook that posts rest alerts and check-in reminders

## Voice
- `app/VoiceDraft.kt`, `app/OnDeviceVoice.kt`, `app/ui/VoiceInput.kt` — hold-to-talk dictation; on-device recognizer only, never the default one

## Pages behind Home
- `app/ui/Page.kt` — page layout, shared with Home
- `app/WorkoutPageModel.kt`, `app/ui/WorkoutPage.kt` — one finished or recorded workout: actions, sets and last time
- `app/ExercisePageModel.kt`, `app/ui/ExercisePage.kt` — one lift: status, time at the load, chart, sessions
- `app/StrengthList.kt`, `app/ui/StrengthPage.kt` — every lift, search
- `app/PastWeeks.kt`, `app/ui/PastWeeksPage.kt` — workouts by week
- `app/ui/BodyPage.kt`, `app/ui/CheckInDialog.kt` — body charts, check-ins

## History
- `app/HistoryViewModel.kt`, `app/HistoryMapping.kt` — recorded workouts, titles, copied text
- `data/CompleteDownload.kt` — paged, count-checked downloads (history, check-ins, exercises, programs); recheck multi-page snapshots before replacing local rows

## Progress and body
- `app/ProgressViewModel.kt`, `app/ProgressText.kt` — progress and body data, wording, check-in writes
- `app/BodyText.kt` — measurement and trend wording
- `app/CheckInDraft.kt` — check-in card dials, one save, when due
- `app/CheckInReminder.kt` — check-in reminder and its alarm
- `domain/Progress.kt` — per-exercise status, readiness, dip alerts
- `domain/Body.kt` — waist and weight trends, goal date, waist flag, chart points
- `domain/ExerciseTrend.kt` — one exercise: top sets, best, sessions at a load, what moved
- `domain/ExerciseCue.kt` — rep comparison with earlier sessions
- `app/WorkoutReview.kt`, `app/ui/CompletionFeedback.kt` — comparison card after Finish

## Coach
- `app/CoachNotesViewModel.kt`, `app/CoachNotesText.kt`, `app/ui/CoachNotesScreen.kt`, `app/ui/CoachNoteStyle.kt` — full checklist, wording and icons
- `domain/CoachNotes.kt` — groups notes: workout, general, other, done
- `data/CoachNotesStore.kt` — latest coach note in Room
- `data/CoachDelivery.kt`, `data/CoachReceiver.kt` — coach request and reply slots, file-backed inbox
- `data/CoachSnapshot.kt`, `domain/WeeklyReview.kt` — 28-day snapshot and weekly findings sent for review
- `app/LocalWorkoutReviewOwner.kt`, `app/ui/LocalWorkoutReview.kt` — on-device review, `coachLab` build only, bound account only
- `app/coachLab/CoachLab.kt`, `data/coachLab/LabCoach.kt` — Coach Lab flavour: local demo coach; `app/standard/CoachLab.kt` is its no-op stub

## Sync and account
- `data/CloudAccount.kt`, `app/CloudViewModel.kt` — Supabase client and sign-in state
- `data/SessionSync.kt` — pushes workouts and check-ins; refreshes all synced data
- `app/UploadRunner.kt` — one upload at a time, outside the workout's action lock
- `data/UploadFailure.kt` — upload errors: offline, account, rejected, other
- `app/NetworkValidation.kt` — notices a validated network
- `data/CheckInUploads.kt` — check-in uploads and deletes in order; a delete waits for an upload in flight
- `data/SessionMapping.kt` — sessions between server JSON, Room rows and push payloads
- `data/ReferenceSync.kt`, `data/ReferenceStore.kt` — exercises and programs from the server, stored in Room
- `domain/Program.kt` — programs, next-workout rotation (continues across republished versions), prefill

## Local storage
- `data/WorkoutDatabase.kt` — Room database and migrations; from v4 on, migrate, never reset
- `data/SessionStore.kt` — sessions, exercises, sets, sync revisions, conflict choices
- `data/CheckInStore.kt` — check-ins: cache, pending, queued deletions
