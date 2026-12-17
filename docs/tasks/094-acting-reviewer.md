# 094 — Reviewer that sorts notes and acts within limits

Status: ready · starting commit `3e78f90` · 2026-12-17

Child of [082](082-autonomous-coach.md). Health owns the coaching rules and every
personal conclusion; this file holds the plan and progress only.

## Outcome

After a workout upload, the scheduled reviewer reads the workout notes and sorts each
one, then acts within fixed limits:

| Note kind | Action | Owner involvement |
|---|---|---|
| Training note | Used in the brief and remembered | none |
| App feedback | Parked in a private Health inbox; reported by `scripts/review-due` at the next Repknot session, where the lead turns it into a task (public wording) and the normal build and review pipeline takes over | none |
| Exercise swap | Brief says whether the swap was right. If right: add the exercise to the catalog and move that session's sets to it | none; told in the brief with undo |
| Program change | Proposal with reason | explicit yes to the exact diff (unchanged rule) |
| Strategic change | Proposal after independent review | review plus yes (unchanged rule) |

Calculated, not frequent: every action is compared with doing nothing; at most one
program proposal per week unless a safety signal; a new change waits for the previous
one's evaluation where one is tracked. These limits live in code, not only in prompts.

## Owner decisions (2026-12-17)

- Moving a session's sets to a newly created exercise is automatic when the reviewer
  judges the swap appropriate. This deliberately relaxes 082's "never overwrite history"
  for this one case: it relabels the exercise only, keeps loads, reps and dates, and must
  be undoable. Flag under `Review:` when implemented.
- As few OKs as possible: reversible actions happen first and are reported with undo;
  OKs stay only where 082 requires them (lasting program changes, strategic changes).
- Quick input: see open decision below.

## Proposed defaults (lead's recommendation, not yet confirmed)

- **Notes are the single input.** Quick input's saved questions and app ideas go nowhere
  today. Retire that saving and point the owner to the exercise note (with the existing
  dictation), which uploads with the workout. Keep Quick input's rest action (task 063)
  or move it next to the rest strip; feature entries are never edited, so record the
  removal as new entries.
- **"Done for you" in the brief.** Each automatic action appears as a brief item with its
  undo ("Moved today's sets to <new exercise>. Write `Coach: undo` in a note to reverse").
  No notifications and no new approval screen.
- **Undo channel:** a `Coach: undo …` note on the next workout, or the laptop coach chat.
  Every automatic action is logged with what is needed to reverse it.
- **Approvals** for program changes stay in the laptop coach chat for now.

## Open decisions

1. Confirm retiring Quick input's question/idea saving (the rest action stays).
2. Confirm "Done for you" items and `Coach: undo` notes as the undo path.

## Plan

1. **Sort notes and park ideas** (Health only, no app change). Writer output gains a
   `notes` classification; code validates it and appends app feedback to a private
   inbox in Health. `scripts/review-due` reports new inbox entries without quoting them.
2. **Action log and undo** (Health). Every automatic action records its reverse; a
   `Coach: undo` note or the laptop chat reverses it.
3. **Exercise swap** (Health + `scripts/repknot`). Catalog insert (reuse `seed-exercises`
   logic) and a session-exercise relabel command with revision bump so the phone syncs;
   reviewer decides; brief reports it with undo. Room/sync impact checked first.
4. **Change limits in code** (Health): weekly proposal budget, safety exception,
   waiting for evaluation.
5. **Quick input** after decision 1 (app slice with e2e flow).
6. Later: exploring reviewer with read-only tools instead of the full bundle, measured
   with the run log against today's token counts.

## Verification

Each Health step: unit tests plus a shadow review on the real history (outcomes only in
this file). Step 3 also: synthetic account relabel and undo on the emulator.

## Handoff

Next action: get answers to the open decisions, then start step 1 in Health.
