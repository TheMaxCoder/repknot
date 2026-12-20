# Project status

Updated: 2026-12-15

## Raise at the start of every session
Parked by the owner (2026-12-11): [050 — Work through Linear tickets and pull requests](tasks/050-pr-and-linear-flow.md).
Mention it in one line and ask whether to start; its defaults are already decided, so don't re-open them.

## Release preparation

[091 — Five follow-ups](tasks/091-five-follow-ups.md) addresses the open findings from
[090](tasks/090-release-cleanup.md), including [048](tasks/048-check-in-delete-intent.md).
[093 — Integration and workflow](tasks/093-release-and-workflow.md) tracks local release
checks. Hold phone builds and live rollout pending configuration recovery and approval.
For the next ordinary upload follow [082](tasks/082-autonomous-coach.md#resume-here).

## Coaching roadmap

For “continue”, read [082 — Autonomous personal coach](tasks/082-autonomous-coach.md)
and resume its current child. It supersedes 051 as the plan; 081 retains its
ordinary-use pilot checks. The harness handoff below remains separate.

Next coaching slice: [094 — Reviewer that sorts notes and acts within limits](tasks/094-acting-reviewer.md)
(step 1 done; next: action log and undo).

Latest slice: [089 — Program rest wins, coach fact gate, scheduled check](tasks/089-coach-gate-and-timer.md)
(ADR [016](decisions/016-scheduled-workout-check.md)). Check the running version before interpreting a result.

## Current state

- Android app/domain/data modules; dynamic dark Compose workout logging, Home/History/
  Progress navigation, complete recorded history and body check-ins.
- Last build verification (2026-11-02): `scripts/check --offline` passed independently
  during task 030 review; installed and checked navigation, history, logger retention,
  and large/narrow phone layouts. See the task for exact results and manual limitations.
- Device smoke test (2026-10-31): installed the existing debug APK on the test phone
  (API 36). Cold launch and force-stop/relaunch succeeded. Screenshots confirmed
  readable content, unobstructed system-bar insets, and dark appearance with both
  light and dark system settings. Original system dark mode was restored. No
  Repknot entries appeared in the crash buffer. No app code changed during testing.
- Task 001 done (2026-10-31): one synthetic set can be logged locally with Room,
  survives force-stop, uses revision-based pending-sync state. Verified by unit tests,
  4 device Room tests, and a manual device run — details in the task.
- Task 003 done: refresh, offline retry, conflict handling, sharing, and authenticated
  `save_session` tested against the dev backend and Android device. See the task for
  evidence and the separately deferred ChatGPT integration.
- Shared startup, task-sizing, and handoff instructions now live in `AGENTS.md`.

## Separate harness work

Harness work: [049 — Close the blueprint gaps](tasks/049-harness-blueprint-gaps.md) (steps 1–3 done:
`scripts/init`, Maestro flows, `docs/features.json` with reviewer-only flags; next: `scripts/check-docs`).

Done locally: [048 — Remember check-in deletion](tasks/048-check-in-delete-intent.md) in 091.

Done 2026-11-28 (delegated to Pi, lead-reviewed, pushed): [045 — Review fixes](tasks/045-review-fixes-coach-and-copy.md),
[046 — Progress new normal](tasks/046-progress-new-normal.md), [047 — Lock-screen rest countdown](tasks/047-lock-screen-rest-countdown.md).
Owner-phone look at all three pending.

[044 — Coach notes brief](tasks/044-coach-notes-brief.md) is done: compact workout
card, one cue on Home, full-screen brief and existing checkmarks. Build and synthetic
emulator checks passed; owner device installation and review pending.

[043 — Home redesign and wavy progress](tasks/043-home-redesign-and-wavy-progress.md) is done:
compact workout card with Preview | Start, Other workouts sheet with per-workout Preview/Start,
coach brief expanded under the card, attention rows, current-workout states, wavy rest/upload bars.
Installed on the phone 2026-11-19; owner check pending.

[042 — Workout editor](tasks/042-workout-editor.md) is done: full-list editor (drag handles,
swipe left to remove with Undo, Move to…, Add after, Replace) before Start and during a workout.
Installed on the phone 2026-11-19; owner check pending.

[041 — Gym feedback 2026-11-19](tasks/041-gym-feedback-2026-11-19.md) is done: substitutes no
longer show the replaced exercise's plan load, Upload shows live steps, finish footer full width.
Pending: owner phone check. The workout customization redesign is task 042.

[039 — Check-in reminder and workout menu](tasks/039-checkin-reminder-and-workout-menu.md): code
done and checked; Mon/Wed/Fri 08:00 check-in reminder, Add exercise/Session notes in the header ⋯.
Pending: owner installs and checks on the phone (steps in the task).

[038 — Coach publishes program changes](tasks/038-coach-publishes-program.md) is done: the
rotation survives program republishes ([ADR 006](decisions/006-program-versions-and-coach-publishing.md));
`../health` publishes briefs and program versions directly. Pending: install the new build, device test.

[037 — Broad dip expiry](tasks/037-broad-dip-expiry.md) is done: dips resolve on recovery,
neutral/red alert rules, History tag; owner to check the real Progress page.

[036 — Privacy gates](tasks/036-privacy-gates.md) is done: pattern check on every commit, check
plus independent AI review on every push (`scripts/install-hooks` once per clone).

[035 — Rest timer while typing, coach notes in the workout](tasks/035-rest-visibility-and-coach-notes-in-workout.md)
is done: Log closes the keyboard, rest strip above the keyboard, per-exercise notes and done
marks; checked on the test phone.

[034 — Coach notes on Home](tasks/034-coach-notes.md) is done: coach briefs published with
`scripts/repknot publish-notes` show on Home in a collapsible card; checked on the test phone.

[033 — Second history scrub](tasks/033-second-history-scrub.md) is done: removed what an
external review found after 031 (backend project ref, real-data quotes in task notes); the
integration-test guard is configurable. Account password changed (2026-11-16).

[032 — Public README](tasks/032-public-readme.md) is done: visitor README, MIT license and
screenshots from invented test data. Published 2026-11-16 as a public GitHub repo with
secret scanning and push protection on; every push runs the privacy gate (036).

[031 — Public history scrub](tasks/031-public-history-scrub.md): first pass, incomplete (see 033).

[030 — Navigation and history](tasks/030-navigation-history.md) is done: Home/History/
Progress shell, recorded workout/exercise browsing and origin-aware Back implemented,
reviewed, checked and installed. Owner visual review is next.

[029 — Focused Home](tasks/029-focused-home.md) is done: flat cards, native workout chooser,
and live Progress summary implemented through the worker, reviewed, checked and installed.
Phone navigation/selection and large/narrow layouts verified; owner visual review is next.

[028 — Explicit per-workout upload](tasks/028-explicit-upload.md) is done: workouts upload only when Upload is tapped (check-ins upload on save since 2026-11-18); finished never-uploaded workouts can be discarded; Settings switch removed; Room v8. Owner phone check of the new buttons pending.

[027 — Workout timing and rest timer](tasks/027-workout-timing.md): timestamps (server + phone v7), rest timer with program-based 2:00/3:00 targets and vibration are implemented and phone-checked. Rest alert: phone notification (vibration, no sound) works; the paired smartwatch does not buzz for it yet — investigation paused, next experiments in the task.

[026 — Flat focused workout logger](tasks/026-flat-workout-logger.md) is done: flat session layout, compact Plan/Last, simplified footer and Light day/Discard menu. Installed and phone-tested (log/edit/delete, RIR, keyboard, notes and selection).

[025 — Compact workout preview](tasks/025-workout-preview.md) is done: compact Plan/Last comparison, fixed Start, full scrollable exercise list, no target suggestion. Installed and device-checked, including local start/discard and back navigation.

[024 — Progress screen redesign](tasks/024-progress-redesign.md) is implemented, checked, installed, and visually inspected at the phone’s current size; owner feedback and interaction/edge-case checks remain pending.

[017 — Workout redesign](tasks/017-workout-redesign.md) is implemented and device-smoke-tested: compact
exercise card, Up next, separated actions, dynamic dark colors, and configured load units.

Milestone [006 — Training data model and program-driven workouts](tasks/006-training-data-model.md)
is done (design: [ADR 002](decisions/002-training-data-model.md); steps delegated per
[docs/delegation](delegation/README.md) as tasks 007–009 and 011–013, lead work in 010).
The phone app previews and starts today's PPL workout, logs and edits sets with last
values from the full imported history ([ADR 003](decisions/003-single-canonical-project.md)),
and keeps each workout local until its Upload action is tapped (task 028).

Milestone [019 — Progress and regression](tasks/019-progress-milestone.md) is done: workout
card ▲/=/▼, Progress screen (statuses, broad dips, exercise history), body card
(waist goal, trends, cut check, check-in entry), light-day flag (tasks 020–023).

Weekly review ([ADR 007](decisions/007-weekly-fresh-eyes-review.md)): run `scripts/weekly-review`
once a week; reports and their triage live in [reviews/](reviews/). First review 2026-11-18 →
[040 — review fixes](tasks/040-weekly-review-2026-11-18-fixes.md) (done; owner phone check pending).

## Next priorities

1. Real logging on the phone from 2026-11-02 (each workout uploads only when Upload is
   tapped, task 028); fix what hurts in the gym.
2. ChatGPT integration, web companion per the PRD; progress follow-ups in task 019.

## Environment and handoff limitations

- Git was initialized on `main` in the normal filesystem view; initial scaffold
  checkpoint: `c4bf2ee`. The sandbox still masks `.git`; Git operations may require
  the normal filesystem view. No hooks or remote were configured.
- `AGENTS.md` exists and Claude Code reads it directly (no `CLAUDE.md`). Fresh-session loading has not been
  tested in Codex, Claude, or Antigravity. Antigravity is not on this session's PATH
  and `.agents` is read-only here. Configure its adapter in an environment that can
  write the tool's native rules directory if automatic loading is absent.
- One-time smoke check per tool: in a fresh session ask it to read repo guidance and
  identify the current task, verification command, and when to create a plan/ADR.
  For automatic-loading verification, ask without explicitly naming the files.
  Correct answers are a useful smoke check, not proof of future compliance.

Operational guidance is in `AGENTS.md`, README, and architecture notes. The two
setup proposals are historical rationale, not required startup reading.
