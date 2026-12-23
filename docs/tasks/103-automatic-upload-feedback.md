# 103 — Show the outcome of automatic upload retries

Status: ready · starting commit `e325c2f` · 2026-12-24

## Outcome and scope

When the app opens, reconnects or signs in and retries a queued workout, Home and the logger reflect that attempt's outcome. A refusal gives the existing reason and discard route. An attempt that succeeds clears old failure text. Preserve the quiet offline message and keep Done independent of the network.

## Plan and progress

1. Reproduce a retry through the same entry point as the app's background refresh, without starting the logger's upload runner. Cover a refusal and clearing a stale failure. Commit the failing regression first.
2. Publish the relevant sync outcome where both background and manual attempts can update it. Check that a check-in or reference refresh failure is described accurately and does not mislabel a workout as refused.
3. Verify Home's row and the logger after a background retry, and preserve the refused-workout exit in [task 100](100-upload-row-proof.md).

## Discovery, verification and handoff

Finding 3 of the [weekly review](../reviews/2026-12-24.md) was confirmed by reading `RepknotApplication`, `SessionSync`, `UploadRunner` and Home's row. Automatic sync updates the refused workout IDs while the displayed reason comes from the screen's runner. No runtime reproduction yet. Start with the synthetic regression, then run `scripts/check` and the affected emulator journeys.
