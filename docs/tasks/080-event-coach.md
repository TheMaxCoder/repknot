# 080 — Event-driven Health reviews

Done. Start b45f2ed. Replace 079 polling with a private wake signal.
Accept on isolated authorization and failure checks, live private delivery,
reconnect catch-up and no idle exports. Keep phone logging independent.

Plan: test a payload-free private broadcast, wire a subscription before
reconciling changes, verify live and retire the interval timer. Fallback if
unavailable: first wake, unlock or startup after mid-afternoon and late check.
Review: canonical database trigger, definer privileges, Realtime read policy,
normal account subscription and reconnect state. No workout publication.

Migration verified and applied alone on the linked canonical project. scripts/check
passed. python3 -B scripts/coach-eval/database.py passed 3 cases including
isolated policy and injected failure. python3 -B scripts/coach-eval/transport.py
passed 1 authenticated case. python3 -B -m unittest discover -s scripts/coach-eval
passed 38. Local Realtime functions are stubs. A separate empty owner signal
reached the installed listener and caused a metadata check only. First connection
failed, a fresh subscription succeeded. No live workout was edited for testing.
The listener restarted, subscribed and reconciled unchanged data. Listener
enabled and active. Legacy timer disabled and inactive. Health deno check
automation/listen.ts, deno test automation/listen_test.ts (2) and python3 -B
-m unittest discover -s automation (7) passed. See ADR 014. Next observe
normal phone upload and physical resume. Nightly runtime pending.
