# 079 — Live coaching via Health briefs

Status: done. Baseline 0b6205d. Parent [051](051-portable-coach.md).

Owner authorized live account, Health, existing subscriptions and background reviews.
Accept when a fresh upload can trigger a checked brief, the next poll is quiet,
feedback and prior decisions inform review, and the timer can be stopped.
Use [ADR 013](../decisions/013-live-briefs.md). Keep offline logging untouched.

Plan and progress
- Verified normal owner export and subscription sign-in.
- Build and test the private Health runner, validate the first review against
  fresh data, enable scheduling and check readback and deduplication.
- Verify repository checks and record remaining handset checks.

Review: real account access and background publication. No program authority.

Health runner installed. The first draft did not clear review. Allow one
revision and require a fresh pass. Authenticated publication and refreshed
readback matched. The enabled user timer skipped an unchanged export.
History comparison tolerates empty sessions. Existing program and Android
code unchanged. Review inputs include recent sessions, older matched lifts,
recent check-ins, active plan, previous briefs, selected Health reviews and
explicit Coach: feedback. This is bounded context, not model training.
The export check and insert are separate operations. A concurrent manual
publication can race the job. Existing notes have no automatic expiry.

Verified: scripts/check and python3 -B -m unittest discover -s scripts/coach-eval
passed (38 replays). Health tests passed (7). User service and timer checked.
No emulator for documentation and private laptop work. No handset inspection.
Next: observe the next ordinary sync, feedback and Home refresh on the phone.
Pause with systemctl --user disable --now health-coach.timer and stop the
health-coach.service unit if running. No mailbox or quick-input transfer.
