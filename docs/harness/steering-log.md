# Steering log

The harness's feedback loop (task 049): when an agent repeats a mistake or a gap in the harness
shows, add a guide (instructions, scaffolding) or a sensor (a check), as code where possible,
then confirm it fires. Keep entries short, newest first. [Verification](verification.md) says when to
add one and which fix to prefer. `Gap:`, `Added:` and `Fires:` are required; write `Fires: not yet` until
the check has been seen failing. A returning mistake names the old entry ("again: 2026-12-23").
Worker-specific misses stay in `docs/delegation/README.md` (miss log).

- 2026-12-25 · review reminder · Gap: `scripts/review-due` called reviewed code unreviewed whenever a
  review started after notes-only commits, and a session passed that warning on without checking it.
  Added: those commits no longer break the chain (sensor fix).
  Fires: `scripts/test-review-due` failed on the old script.

- 2026-12-24 · full suite · Gap: one batch ran the full suite three times (49 of 135 minutes); two runs were on
  code that later fixes changed, one was started twice after a 10-minute limit killed it, and the written
  order (suite, then review) had been skipped once without anything noticing.
  Added: `scripts/e2e` refuses a run without flow names, `--final` runs only what lacks a pass, and
  `scripts/install-phone` refuses untested code (sensors); the order in [verification](verification.md#the-full-suite) (guide).
  Fires: `scripts/test-e2e-evidence` and `scripts/test-install-phone` fail when either refusal is removed.
  Not yet seen: a whole batch with one full run.

- 2026-12-24 · emulator (again: 2026-12-24) · Gap: `scripts/init` run alone only tested the lock, so its build
  could still land in the middle of another session's flows (found by a change review).
  Added: it holds the lock until READY (sensor).
  Fires: `scripts/test-init-lock` failed on the old script.

- 2026-12-24 · screens · Gap: leads and workers drove the emulator and read screenshots themselves, about
  a quarter of a session's cost, and this log was named in no instruction, so few sessions knew it.
  Added: `scripts/witness` (sensor: a cheap model, pass/fail/unsure with a screenshot), risk tables and
  `Prevent:` lines enforced by check-docs (sensor), [verification](verification.md) and a one-time hint (guide).
  Fires: on a throwaway build with four planted visual bugs it failed exactly those four and passed the
  four good screens; the docs rules fail on fixtures. Not yet seen: a session using it unprompted.

- 2026-12-24 · emulator · Gap: two sessions shared the emulator, and one installed its build under the
  other's screen check, which then "passed" screens of the wrong build.
  Added: a lock that `scripts/e2e` and `scripts/witness` hold and `scripts/init` waits for (sensor);
  witness stops when the installed build changes.
  Fires: `scripts/test-witness` replaces the build mid-run and gets no verdict from after it.

- 2026-12-23 · boundaries · Gap: "no DAO calls in UI" was only prose; `LocalWorkoutReview.kt` read
  the database directly for ten app commits before it was moved out.
  Added: `scripts/check-ui-storage` in `scripts/check` (sensor), for files under `app/ui/` only.
  Fires: a DAO import added to a screen in a scratch clone failed `scripts/check` with file, line
  and fix. Replayed on the last 80 app commits, it fails only those ten.

- 2026-12-20 · decisions · Gap: 16 ADRs amended each other (coaching in 9 files), and three
  stated rules the code no longer followed. Added: 4 topic files of current decisions, changed
  in place (guide) + check-docs rules: Status/Updated, "Revisit when", 250-line cap (sensor);
  the weekly review now asks for decision drift. Fires: the rules failed on a broken copy.

- 2026-12-20 · docs · Gap: docs/ kept every finished task and report (147 files, a 165-line status
  diary), links rotted unnoticed (one broken ADR link), and nothing removed old records.
  Added: `scripts/check-docs` in `scripts/check` (sensor) and `scripts/tidy` + a `review-due` line (guide).
  Fires: found the broken link on first run; failure cases tested; reminder printed with a test base.

- 2026-11-30 · features · Gap: "works" lived in prose and the author judged its own work.
  Added: `docs/features.json` + `scripts/features validate` in `scripts/check` (sensor: append-only,
  passing entries need a reviewer's flip-true); change-review gives the verdicts (ADR 009).
  Fires: validate rejects a hand-flipped `passes` and edited/removed entries (tested); a fresh
  agent (pi, no chat history) answered that only the reviewer flips and workers never edit the
  file. It also found the status page naming a finished step: a drift rule for step 4.

- 2026-11-30 · e2e · Gap: nothing drove the real app; UI changes were checked by hand, and
  "checked on the emulator" in a commit could not be re-run by a reviewer.
  Added: Maestro flows in `e2e/` and `scripts/e2e` (sensor: per-flow pass/fail tied to a commit).
  Fires: confirmed — a flow with a wrong assertion fails with the failing step named, exit 1.

- 2026-11-30 · boot · Gap: the emulator recipe lived only in agent memory; each session rebuilt it
  by hand and sometimes left the software-rendered emulator running.
  Added: `scripts/init` (guide: boot/reuse, install, launch, READY or FAILED with a FIX line;
  `--stop`) and AGENTS.md "Checks" (when to boot).
  Fires: partly — a fresh agent asked how to verify a Compose change answered `scripts/e2e`
  (boots via `scripts/init`) and `--stop` afterwards; not yet seen in a real unprompted task.
