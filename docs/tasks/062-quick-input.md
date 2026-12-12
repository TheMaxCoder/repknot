# 062 — Offline quick input

Status: done · starting commit `9eeb1dd23bc21c3285ece0573dcf67cee6f787f2`

## Outcome and scope

M6 of [051](051-portable-coach.md). Capture an exercise question or an isolated app idea in seconds during training. Owner's private device, offline even after restart. No live delivery. Voice and rest actions follow separately.

## Delegated implementation

- Modify only android/app Kotlin, strings and JVM tests and add e2e/quick-input.yaml. Lead handles documentation, features, verification on emulator and commits. No private files, .env, device or network access, git staging or commits.
- Add one "Quick input" row to WorkoutOptionsSheet when in progress with selected exercise. Open a compact scrollable dialog, bound to session and current exercise identity, cancel on context change. Show exercise name for "Exercise question" (default) and separate "App idea" choice. Explicit selection determines routing. Clear draft on switching category, dismiss or cancel. No automatic parsing, ambiguous text never runs commands. No required typing for normal logging. Leave room to add rest controls later.
- Honest "Saved on this device only" explanation, short multiline input (500 chars max), Cancel and Save (disable blank/invalid and while saving). No save on dismiss. Show saved items for selected category with individual delete in same dialog (scrollable, newest first, accessible labels). Questions scoped to exercise across sessions (exercise ID filter, retain session and session-exercise IDs for context). App ideas device-wide, separate file and type, only independent id, timestamp and text, zero training metadata. No clipboard, logs, intents, remote calls, issue creation, workout mutations or transcript in saved instance state.
- Small local app-private noBackupFilesDir storage, serialize writes off main thread, atomic replacement, avoid data loss on corruption or errors, surface failure and retain input. No Room changes, libraries or broad abstractions. Exercise and idea data never mixed. JVM-test persistence across reopening, multiple saves/delete, isolation including raw idea file, invalid input, failure. Use synthetic data only.
- Maestro flow from common/start-at-home, Start, cancel, save synthetic question, force stop/reopen, assert retained, check isolation, save idea, verify and delete both, discard via common flow. Keep other flows working including discard. Run scripts/check and report. No other edits.

## Progress, verification and handoff

Existing exercise notes are part of the workout record, so capture uses a separate private queue.

Two versioned files use atomic replacement and checksums. The device keeps
saved items until individual deletion or removal of app data. No per-login
separation on this single-owner installation. Drafts are deliberately transient.
Only explicit Save retains text, including anything typed by the user in an idea.

Verified scripts/check and python3 -B -m unittest discover -s scripts/coach-eval
(19 passed). The first install overlapped a build and failed on missing APK
metadata. Serialized rerun passed scripts/e2e e2e/quick-input.yaml in airplane
mode. Inspected menu, draft and saved question. Checked original synthetic
workouts unchanged. Five JVM storage tests include damaged files, failed write,
exercise scope and idea isolation. No live service or owner phone tested.
Next integrate the one-rest action and run the full suite on that build.
