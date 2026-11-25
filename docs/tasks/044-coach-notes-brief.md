# 044 — Coach notes brief

Status: done · starting commit `c85f146`

## Outcome
- Home keeps Preview, Start and Other workouts in a shorter card. Tapping the Coach notes card opens a dedicated brief; Home shows one unfinished workout-relevant cue, falling back to a general cue.
- Read the brief as a single list, with today's notes first, no category badges or separate exercise headings. Keep the existing checkmark action, device-local done state and undo. Returning Home shows the next cue.
- Keep the workout logger, stored note format, publishing, upload and sync behavior unchanged.

## Plan and verification
- Wire the Home card and detail route for suggested and current workouts. Use existing grouping and published note text.
- Add tests for priority/next cue and line handling. Run `scripts/check --offline` and test device behavior with synthetic notes if available.

## Results
- `scripts/check --offline` passed: debug build, lint and JVM tests. Focused JVM tests cover published note formatting and priority after marking a note done.
- On an isolated offline API 36 emulator seeded with invented data: verified the compact workout card and chooser, Preview and direct Start, opening the full brief, marking a cue done, Back updating the Home cue, undo restoring it, and resuming an active workout after reading the brief.
- The owner’s device and real records were not used; installation and visual review there are pending.

## Follow-up
- Installed the original redesign on the owner’s phone. The owner then requested checked notes move below a divider. Updated the brief to place completed notes last and restore the original priority when unchecked.
- Follow-up passed `scripts/check --offline` and an offline emulator check for move-to-bottom and undo. The test emulator was shut down. The follow-up has not been installed on the owner’s phone.
