# ADR 014 — Private workout change signal

Accepted 2026-12-12. [080](../tasks/080-event-coach.md) supersedes the
timer and no-hosted-schema assumption in [013](013-live-briefs.md).

Repeated exports do unnecessary work between uploads. A fixed wake window
could miss a late upload. Replicating workout rows would expose more data
than needed. Send an empty private broadcast from a trigger on session
changes. An authenticated receiver can subscribe only to its own topic.
A narrowly scoped definer function calls the managed sender. Catch send
errors and keep review outside the upload transaction.

The Health user service subscribes before comparing session count and
latest update time on connect, notification and a nightly safety check.
Store only a digest locally. Retry failures and drain changes during review.
A dropped connection delays advice until reconnect. An undelivered signal
can delay it until the nightly check. The marker is a change hint, not a
revision ledger. The regular Health export still determines review content.
Stop the listener and review service to pause local processing. The database
continues to emit empty signals. No phone or program authority changes.
