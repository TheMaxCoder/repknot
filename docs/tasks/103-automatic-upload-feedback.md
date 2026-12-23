# 103 — Show the outcome of automatic upload retries

Status: in progress · starting commit `90146a1` · 2026-12-24

## Outcome and scope

When the app opens, reconnects or signs in and retries a queued workout, Home and the logger reflect that attempt's outcome. A refusal gives the existing reason and discard route. An attempt that succeeds clears old failure text. Preserve the quiet offline message and keep Done independent of the network.

## Plan and progress

Do this after task 102 in the same branch; both change `SessionSync`, the view model and Home's row.

1. **Regression first.** Call the sync the way `RepknotApplication.refresh` does, without
   `UploadRunner.start()`: a refusal must give Home and the logger its reason, and a later
   success must clear an old failure.
2. **One owner.** `SessionSync` publishes why workouts did not upload on the last attempt, whoever
   started it. `UploadRunner` keeps only running and run-again. The value is:
   - the first workout push failure, if the workout step ran; null if every push succeeded;
   - if the sync stopped before the workout step, that failure's kind, but never "refused":
     no workout was sent, so a refusal of another request counts as other;
   - unchanged when the sync is cancelled. A failed check-in or coach-note sync alone does not
     set it, since the workouts went through.
   Keep the rules in a pure function with unit tests. Offline keeps the calm waiting line, and
   the banner after a tapped upload stays as it is.
3. Check Home's row and the logger after an automatic retry, and that a refused workout can still
   be discarded ([task 100](100-upload-row-proof.md)). Update sync and data §4 with the code.

## Discovery, verification and handoff

Finding 3 of the [weekly review](../reviews/2026-12-24.md) was confirmed by reading `RepknotApplication`, `SessionSync`, `UploadRunner` and Home's row. Automatic sync updates the refused workout IDs while the displayed reason comes from the screen's runner. No runtime reproduction yet. Start with the synthetic regression, then run `scripts/check` and the affected emulator journeys.
