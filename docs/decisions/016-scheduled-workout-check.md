# ADR 016 — Scheduled workout check instead of a resident listener

Accepted 2026-12-14 (owner decision). Supersedes the Health listener part of
[014](014-workout-signal.md); task [089](../tasks/089-coach-gate-and-timer.md).

## Context

ADR 014 kept a realtime subscription open on the laptop around the clock. In
ordinary use it dropped every one to three hours and restarted, and it failed once
per boot before the data volume was mounted. The owner trains about once a day at a
consistent time and reads advice before the next workout, so seconds of latency buy
nothing. The owner asked for no permanent connection.

## Decision

A one-shot check signs in, compares the same metadata digest with the local
watermark and starts the review only on a change or while a review is still open.
A user calendar timer runs it shortly after the usual finish, again in the early
evening and at night. A time that passes while the laptop sleeps or is off runs once
on resume or boot (systemd calendar catch-up), which covers "check when I come back".
The check retries the network briefly after resume. Units require the data mount.

## Alternatives

- Keep the listener: works, but holds a connection all day for one event.
- Resume or unlock hook: needs a resident D-Bus watcher or root sleep hook; the
  calendar catch-up already covers resume after the usual finish.
- Poll every few minutes: repeated sign-ins for no benefit.

## Consequences

An upload is reviewed at the next check (at most a few hours later, before the next
day's workout). The database trigger and private broadcast from 014 remain and
are now unused by the laptop; removing them would be a separate hosted migration.
Pause by disabling the check timer.
