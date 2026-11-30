# Steering log

The harness's feedback loop (task 049): when an agent repeats a mistake or a gap in the harness
shows, add a guide (instructions, scaffolding) or a sensor (a check), as code where possible,
then confirm it fires. Three lines per entry; newest first. Worker-specific misses stay in
`docs/delegation/README.md` (miss log).

- 2026-11-30 · boot · Gap: the emulator recipe lived only in agent memory; each session rebuilt it
  by hand and sometimes left the software-rendered emulator running.
  Added: `scripts/init` (guide: boot/reuse, install, launch, READY or FAILED with a FIX line;
  `--stop`) and AGENTS.md "Device checks" (when to boot).
  Fires: pending — confirm a fresh session uses `scripts/init` unprompted for a UI check.
