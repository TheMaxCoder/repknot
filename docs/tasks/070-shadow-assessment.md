# 070 — Read-only assessment replay

Status: done · starting commit `4cce28582e47b0c7740e8849d0c7f40b135237a4`

## Outcome and scope

[051](051-portable-coach.md), [ADR 012](../decisions/012-health-workspace.md). Route the existing synthetic delivery replay through one read-only assessment. No live workspace, provider, service, new memory store or publication.

## Plan and progress

1. Accept a verified snapshot handle and explicitly scoped Health guidance. Show a fake assessor only numbered findings and selected context. Accept silence or one exact selection; assemble v1 locally.
2. Recheck the trusted inputs and expiry after the wait. Test correction, withdrawal, malformed and action-like replies, prompt minimization and the existing Android wire frame.

## Decisions, verification and handoff

The host supplies approved guidance and a verified current snapshot; the fake assessor gets only selected excerpts, numbered signals and exposure counts. It may stay silent or choose an observation, never provide a publishable payload. The host rebuilds the same packet and exact candidate bytes after waiting. Changed guidance, lost access, corrections and expiry drop the result. A current handle must also check refresh generation; the actual cross-process handoff remains unwired.

`python3 -B -m unittest discover -s scripts/coach-eval` passed 38 including the Deno projection to assessment and the existing job to Android frame. A separate synthetic Deno process verified denial of filesystem, environment, network, process and FFI permissions; a command-bearing reply was rejected. `scripts/check` passed. No emulator needed. These checks do not sandbox real provider CLIs or prove their retention policies. No personal context, publisher, workspace write or live call.

Review: applicability relies on a trusted host re-reading scope. No new privileges. Next seek authorization for isolated synthetic backend verification, not access to the canonical project. Podman is available but no matching local database image was listed.
