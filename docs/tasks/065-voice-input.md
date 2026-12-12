# 065 — Dictate a Quick input draft on device

Status: in progress · starting commit `bdbe129f66da480270bd9441d0a3b6fbff097881`

## Outcome and scope

M6 of [051](051-portable-coach.md). Hold to speak, release to finish, edit the draft and explicitly Save. Support both categories without changing their storage or routing. No background capture, audio storage, remote recognition fallback, commands, automatic saves or new dependencies. Typed input must work without microphone access.

## Plan and decisions

1. Implement a short-lived capture controller. JVM-test cancellation, errors, denial, empty/oversize results, stale callbacks and inert command-like text. Scope each attempt to its dialog, category and exercise. Append to existing typed text without truncating it.
2. Use Android's on-device recognizer only (API 31+, confirmed in the installed SDK). Request microphone permission only on explicit interaction. Never start listening from a permission callback. Provide an accessible start/stop action. Cancel on background, dismissal or context change. Bound waiting time and release the recognizer.
3. Update the synthetic Quick input journey, inspect the UI, run build, replay and emulator checks. Document platform limitations and remaining physical checks. No real recordings or accounts.

## Verification and handoff

Baseline: app supports API 26+, no microphone permission or speech integration. Existing drafts are transient and limited to 500 characters. Controller complete. `scripts/check` passed including five VoiceDraftTest cases with a synthetic capture. No hardware or permission UI tested in this step. Next wire the platform and dialog. Unrelated harness and review files stay separate.
