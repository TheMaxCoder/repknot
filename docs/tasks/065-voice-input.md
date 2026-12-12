# 065 — Dictate a Quick input draft on device

Status: done · starting commit `bdbe129f66da480270bd9441d0a3b6fbff097881`

## Outcome and scope

M6 of [051](051-portable-coach.md). Hold to speak, release to finish, edit the draft and explicitly Save. Support both categories without changing their storage or routing. No background capture, audio storage, remote recognition fallback, commands, automatic saves or new dependencies. Typed input must work without microphone access.

## Plan and decisions

1. Implement a short-lived capture controller. JVM-test cancellation, errors, denial, empty/oversize results, stale callbacks and inert command-like text. Scope each attempt to its dialog, category and exercise. Append to existing typed text without truncating it.
2. Use Android's on-device recognizer only (API 31+, confirmed in the installed SDK). Request microphone permission only on explicit interaction. Never start listening from a permission callback. Provide an accessible start/stop action. Cancel on background, dismissal or context change. Bound waiting time and release the recognizer.
3. Update the synthetic Quick input journey, inspect the UI, run build, replay and emulator checks. Document platform limitations and remaining physical checks. No real recordings or accounts.

## Verification and handoff

- `6e40286`: controller and five VoiceDraftTest cases. Synthetic final callbacks cover append, duplicate results, stale contexts, command-like words, timeout, denial and unavailable recognition. Typed text survives failure. No transcript over 500 characters is accepted.
- Integration: optional microphone permission and hardware feature, service visibility, isolated on-device recognizer, Quick input controls and F025. Bound listening to 30 seconds and processing to 10 seconds. Back or Cancel voice during capture cancels only that attempt. Moved cancellation to the dialog action row after the first layout shrank the press target while held.
- `scripts/check` passed, `python3 -B -m unittest discover -s scripts/coach-eval` passed 19, `scripts/e2e e2e/quick-input.yaml` passed and `scripts/e2e` passed all seven in airplane mode. Used host graphics after the default launcher selected software. A no-install boot did not find the app; normal `scripts/init` restored it and the original synthetic history matched before testing.
- Inspected the permission prompt, denial, one-time grant, hold, silence and Back cancellation. No listening on grant. The revised button stayed full width. Original session, exercise and set digests matched afterward. Microphone access revoked, user-set flag cleared; Android retains a one-time flag with access denied. `scripts/init --stop` completed.
- Review: new optional microphone permission; no backend or inbox changes. Device flow discards disposable synthetic workouts. The silent emulator tests fallback, not transcription quality. No physical device, screen reader or unsupported OS run. On a supported phone in airplane mode, hold to dictate a synthetic phrase, release, edit, switch categories to discard, then dictate again, Save and delete. Check accuracy in gym noise separately. Next: 051's synthetic delivery integration.
