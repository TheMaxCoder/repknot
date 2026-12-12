# 069 — Reject mixed refresh generations

Status: done · starting commit `7175fa615d170ad6e7eeca1c0d72ab209115d4f0`

## Outcome and scope

[051](051-portable-coach.md), [ADR 012](../decisions/012-health-workspace.md), [068](068-refresh-views.md). Exercise a fail-closed handoff from one synthetic refresh to a read-only assessment. Temporary directories only. Do not change the live writer or add a second history store.

## Plan and progress

1. Bind both views to a single refresh attempt. Reject overlapping attempts and invalidate older handles even for identical compact bytes.
2. Test interruptions at file boundaries, partial and out-of-band edits, stale handles, contention and recovery. Verify only complete bytes are returned with transient evidence.

## Decisions, verification and handoff

Use a cooperative lock, an opaque generation marker and transient content hashes. Never write technical evidence. This guards the assessment reader, not arbitrary readers of mutable files. No claims about live paging, power loss or uncooperative processes. `HandoffReplay` allocates its own temporary directory, locks before loading and clears the previous marker. It exposes a read handle only after all six synthetic files are complete. The reader checks the generation and expected hashes under the same lock and returns verified copies. A restart loses the handle and requires a fresh assessment. A later consumer must check again after waiting for a model.

`python3 -B -m unittest discover -s scripts/coach-eval` passed 32 tests, including four Deno tests with read/write grants restricted to temporary storage. Tested load failure, interruption after each file, partial/missing/replaced files, same-byte correction, a concurrent reader/writer and recovery. Review: the simulated writer uses a separate generation marker, not a new field in the compact export. It does not restore partially written data for ordinary Health readers or replace the live writer. Next: exercise a synthetic read-only assessment with a correction while it waits.
