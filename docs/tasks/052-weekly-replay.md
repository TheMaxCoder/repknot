# 052 — Replay synthetic weeks for the coach

Status: done · starting commit `1a6fbe327c8c4b052ffe75d51f5b69da3c827f54`

## Outcome and scope

[051 M1](051-portable-coach.md) needs repeatable performance evidence before
introducing a model. Pure Kotlin and invented fixtures only. No providers, live
exports, database writes, UI, prescription changes or muscle growth estimates.

## Plan and progress

- [x] Inspect the export and domain mapping. Exported sessions carry local date,
  number, ordered exercises, prescription, recorded sets and optional rounded
  session minutes. No per-set timestamps, stable exercise IDs or sync revisions.
  Do not join by display name. SessionMapping.pastSessions uses UTC midnight as
  a carrier for performedOn, drops unitless sets and loses conflict and clock
  fields. A later adapter must flag incomplete inputs before that loss.
- [x] Replay an improving exercise alongside a flat one. Require traceable evidence
  and identical output after shuffling or repeating an event.
- [x] Verify holds and abstention with incomplete, incompatible and stale records.
- [x] Run domain tests and scripts/check. Link results in the parent handoff.

## Decisions and verification

Use an explicit through-date in the training calendar. Compute seven-day activity
and a rolling 28-day context. Match stable exercise IDs and reuse domain compare.
A flat run is an observation to investigate, never a prescription.

Review: provisional replay policy. Use the latest valid attempt in the week
and report exclusions separately. Keep the same exercise position, unit, mode,
top load and top set count. Stop at a gap of at least 14 days between eligible
attempts. The flat flag requires four or more comparable exposures spanning at
least 21 days, all matching the latest by the domain rule. These are trial
thresholds, not validated coaching rules. The window comparison uses the earliest
eligible attempt, which may cover less than four weeks. Do not describe a short
window as a full month. The week list contains eligible sessions, not attendance.

From the project root, `(cd android && ./gradlew :domain:test --tests '*WeeklyReviewTest' --offline)`
passed all ten tests. `scripts/check` passed feature validation, debug build,
lint and unit tests. No device checks for pure domain logic. No live integration.

## Handoff

M1 complete. Next start M2 in [051](051-portable-coach.md) using a fake
provider and the same invented evidence. No unfinished changes for this slice.
