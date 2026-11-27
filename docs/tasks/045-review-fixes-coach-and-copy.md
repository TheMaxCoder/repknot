# 045 — Review fixes: coach cue context, brief headline, copied workout header

Status: done · starting commit `54527fa`

Source: independent review of the commits up to `54527fa` (findings P2, P2, P3). Owner
agreed to fix all three before pushing.

## Outcome / acceptance
1. **Exercise name on scoped cues.** A coach note item with an `exerciseId` whose name is in
   `CoachNotesUiState.exerciseNames` shows that name on a small line directly above its
   action text, both on the Home card cue (`CoachNotesCard`) and in each row of the full brief
   (`CoachNotesScreen`), done rows included. Items with `exerciseId == null`, or whose id has
   no name in the map, show no name line. No group headings (044 decision stands).
   Style: `labelMedium`; on Home use the card's content color at ~0.8 alpha, in the brief use
   `onSurfaceVariant`.
2. **Headline in the full brief.** When the note has items, show `note.headline` as a
   `bodyLarge` paragraph between the workout/date context line and the note list, unless it is
   blank or equals the action line (`coachNoteLines(text).first`) of any item, compared after
   trimming, ignoring case and trailing `.!` punctuation. The no-items case keeps today's
   behavior. Home card unchanged apart from rule 1.
3. **Copied/shared workout header.** `formatSession` (used by History's Copy workout and the
   workout Share action) appends to the first line, after the title, ` · Light day` when
   `row.light` is true, then ` · N min` when both `startedAt` and `finishedAt` are set and
   `finishedAt >= startedAt` (same rule as History's `duration`). Order: light day first, then
   duration. Move History's private `duration` into a shared non-UI helper (e.g. in
   `HistoryMapping.kt`) and use it in both places so they cannot drift. Nothing else in the
   copied text changes; upload status and sync state stay out of it.

## Scope
Modify: `android/app/src/main/java/com/repknot/app/ui/CoachNotesCard.kt`,
`android/app/src/main/java/com/repknot/app/CoachNotesText.kt`,
`android/app/src/main/java/com/repknot/app/WorkoutViewModel.kt` (`formatSession` only),
`android/app/src/main/java/com/repknot/app/HistoryMapping.kt`,
`android/app/src/main/java/com/repknot/app/ui/HistoryScreen.kt` (use the shared duration helper),
and app JVM tests under `android/app/src/test/java/com/repknot/app/`.

Out of scope (do not modify): domain `CoachNotes.kt` grouping, the stored note format,
`scripts/repknot` publishing, sync/upload code, Progress code, `RestAlert.kt`.

## Plan
1. Change `coachHomeCue` to expose the chosen item (or add a sibling helper) so the card can
   look up its exercise name. Add a pure helper for the name line
   (`coachCueExercise(item, names): String?`) and one for rule 2 (`briefHeadline(note): String?`).
2. Wire both into the composables.
3. Update `formatSession` + shared duration helper.
4. JVM tests: name present / null id / unknown id; headline shown / blank / duplicate of an
   item action (case and trailing period differ) / no items; formatSession with light+duration,
   light only, duration only, neither, `finishedAt < startedAt`. Update the existing
   `SessionShareTest` expectation only if its fixture is light or has timestamps; record any change.
5. `scripts/check --offline` must pass. Commit (one commit for 1+2, one for 3 is fine).

## Progress
- Implemented scoped exercise labels, distinct full-brief headlines, and shared History/copy
  duration formatting; added the specified JVM cases. Existing `SessionShareTest` expected text
  was unchanged: its fixture has neither light day nor timestamps.

## Verification
- `scripts/check --offline` — passed (debug build, lint and available unit tests).
- `git diff --check` — passed.
- Pending lead: emulator (test2 synthetic data) visual check of the Home cue and brief with a
  scoped note and a distinct headline; paste of a copied light workout.

## Decisions and discoveries
- The existing History duration rule is shared unchanged. Headline comparisons trim whitespace
  and trailing periods/exclamation marks and ignore case.

## Handoff
- Implementation and automated checks are complete; next, lead performs the synthetic emulator
  visual and copy/paste checks above, then marks the task done. No known blockers or unfinished
  code changes.

## Lead review (2026-11-28)
- Diff read against the spec; `scripts/check --offline` re-run: passed.
- Not verified by the lead: the emulator visual check (test2 currently has no coach note on Home)
  and a paste of a copied light workout. Covered by JVM tests only; owner-phone look pending.
