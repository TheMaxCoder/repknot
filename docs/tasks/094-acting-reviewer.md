# 094 — Reviewer that sorts notes and acts within limits

Status: in progress · starting commit `3e78f90` · 2026-12-17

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
- Confirmed 2026-12-17: notes are the single input, "Done for you" brief items with
  `Coach: undo` notes are the undo path, and the defaults below apply.
- New exercises get an appropriate name: the movement as the catalog already names it plus
  the equipment actually used, as the owner calls it, in parentheses, e.g. "Shoulder press
  (cable machine)" for a press done on a machine it is not usually done on (owner rule,
  2026-12-18; the example is invented); the unit
  matches what was logged; existing exercises are never renamed.

## Agreed defaults

- **Notes are the single input.** Quick input's saved questions and app ideas go nowhere
  today. Retire that saving and point the owner to the exercise note (with the existing
  dictation), which uploads with the workout. Keep Quick input's rest action (task 063)
  or move it next to the rest strip; feature entries are never edited, so record the
  removal as new entries. Done in task 106: Quick input is gone and the rest action is in the
  exercise sheet.
- **"Done for you" in the brief.** Each automatic action appears as a brief item with its
  undo ("Moved today's sets to <new exercise>. Write `Coach: undo` in a note to reverse").
  No notifications and no new approval screen.
- **Undo channel:** a `Coach: undo …` note on the next workout, or the laptop coach chat.
  Every automatic action is logged with what is needed to reverse it.
- **Approvals** for program changes stay in the laptop coach chat for now.

## Plan

1. **Sort notes and park ideas** (Health only, no app change). Writer output gains a
   `notes` classification; code validates it and appends app feedback to a private
   inbox in Health. `scripts/review-due` reports new inbox entries without quoting them.
2. **Action log** (Health; undo note deferred by the owner 2026-12-20). Every automatic action records its reverse; a
   `Coach: undo` note or the laptop chat reverses it.
3. **Exercise swap and rest changes** (Health + `scripts/repknot`). A rest-time change
   request is published as a new program version with only that rest changed, reported
   with undo. Catalog insert (reuse `seed-exercises`
   logic) and a session-exercise relabel command with revision bump so the phone syncs;
   reviewer decides; brief reports it with undo. Room/sync impact checked first.
4. **Change limits in code** (Health): weekly proposal budget, safety exception,
   waiting for evaluation. Done with the weekly review (2026-12-23): one proposal a week.
5. **Quick input** after decision 1 (app slice with e2e flow). Done in task 106.
6. Later: exploring reviewer with read-only tools instead of the full bundle, measured
   with the run log against today's token counts.

## Verification

Each Health step: unit tests plus a shadow review on the real history (outcomes only in
this file). Step 3 also: synthetic account relabel and undo on the emulator.

## Progress

- Step 1 done: Health `d300cc6` sorts notes into training notes and `app_feedback`,
  parks new ideas in Health `inbox/app-ideas.jsonl` (also when the brief is held);
  `scripts/review-due` reports the count without quoting it. Shadow review on the real
  history verified in one round; no upload with app feedback seen yet.
- Step 1b done (2026-12-20, Health `d84f1c4`): a note asking for a rest change was filed as
  training advice and went unanswered. Every latest-workout note is now numbered and must be
  sorted as training, change_request or app_feedback; a change request names its route
  (program, app, already) and the brief item that answers it; code rejects a draft that skips
  one; the run log records kinds and routes. Shadow review of that workout: sorted as a change
  request and answered.
- Owner decision 2026-12-20: rest-time change requests are small reversible actions, applied
  automatically with undo once step 2 ships ([coaching decisions](../decisions/coaching.md) 3);
  step 3 gains "apply a rest change as a new program version".
- Step 2 (log only) and step 3's rest change done (2026-12-20, Health `62bbce3`): route `rest`
  with `{exercise, seconds}`, checked in code (known slug, 30-300 s in 15 s steps, one per
  exercise); after the brief is verified, `automation/actions.py` publishes a version with only
  that rest changed (verified in code), logs it with the previous values in
  `actions/log.jsonl`, and commits both. Idempotent per action id; skips when the program file
  is not the live version; restores the file if publishing fails. Owner decisions: the undo
  note waits until needed; reversing is the laptop coach working from the log. Verified: Health
  unit tests (52) pass; the program file and the live export are in step. Not verified: a real
  upload with a rest note (the next one will show it; check the log and the new version).
- Before this task, the same evening (Health `1cc3bcf`, `48628b8`, `1272c98`): cheaper
  model, per-call run log with tokens, carry list and a fixing editor so a review finishes
  in one round (about three calls).
- Weekly review (2026-12-23, Health `aa2f505`, live on the owner's yes): one weekly brief from
  code-found signals (goal trend, time since a lighter workout, lifts rising, falling, flat or off
  plan), quiet updates after uploads, and advice that expires
  ([coaching decisions](../decisions/coaching.md) 2 and 4). Unit tested, rehearsed without
  publishing and independently reviewed; the daily deadline check is removed.
- Side request: rest alert chime (channel `rest_alert_chime`, F037).

## Handoff

Next action: check the first live weekly brief (due 2026-12-24) and ask whether it helped; then step 3's
exercise swap (catalog insert and relabel with undo data in the log). The `Coach: undo` note path waits until the owner needs it.
