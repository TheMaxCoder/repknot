# Commands

The everyday commands (`scripts/check`, `scripts/features`, `scripts/init`, `scripts/e2e`,
`scripts/install-phone`) are in `AGENTS.md`. The rest:

- `scripts/db push` / `scripts/db test` — apply migrations / run pgTAP tests on the linked
  dev project (refuses any other project). Tests must roll back; see existing test layout.
- `scripts/repknot …` — CLI as the signed-in user (`--as test2` for the second user).
- `scripts/tidy [--yes|--count]` — remove finished task files and review reports already on
  `origin/main`, unlinking them. Read one later: `git log -1 --format=%h -- '<path>'`, then
  `git show <hash>^:<path>`.
- `scripts/check-docs` — the docs rules alone (links, task statuses and risks, status page, steering log,
  review triage, orphans); part of `scripts/check`, tested by `scripts/test-check-docs`.
- `scripts/witness` — see `--help`; `WITNESS_MODEL` picks another model, `scripts/test-witness` tests its
  rules without a device (part of `scripts/check`).
- `scripts/test-init-lock`, `scripts/test-install-phone` — the emulator stays held during an install; the phone
  install refuses untested code. Stubbed, no device; part of `scripts/check`.
- `scripts/test-e2e-evidence` — the evidence writer and reader with a stub Maestro; part of `scripts/check`.
- `scripts/check-ui-storage` — screen files (`app/ui/`) name no DAO, database or Room type; part of
  `scripts/check`, tested by `scripts/test-ui-storage`.
- `scripts/check-code-map [--confirm <path>…]` — every Kotlin source has a line in `docs/code-map.md`
  and named files keep their confirmed classes; `--confirm` records a reread line. Part of `scripts/check`,
  with `scripts/test-code-map` testing it on a fixture.
- `scripts/airtable-normalize <export-dir>` — regenerate import-ready CSVs from a
  private Airtable export (`private-data/README.md` describes the layout).
- `python3 -B scripts/coach-eval/database.py` — synthetic sync and mailbox checks
  in temporary local PostgreSQL 17 (rootless Podman, Python and Deno). Downloads
  the pinned image if missing. No host port, database URL or workspace mount.
  Removes its containers after the run; the image stays cached. This is not a
  Supabase authentication or Android transport test. Do not deploy the replay SQL.
- `python3 -B scripts/coach-eval/transport.py` — authenticated local HTTP replay.
  Requires Linux, rootless Podman, `nsenter` and Python. Pulls pinned PostgreSQL,
  Supabase Auth and PostgREST images if missing. Private loopback only, with
  disposable accounts, no host ports, no linked project or app launch. Tests
  owner isolation, API restart, session renewal, withdrawal and upload retry.
- `python3 -B scripts/coach-eval/android_transport.py` — same isolated services,
  plus `socat` and temporary host loopback listeners for the synthetic emulator.
  Use only the read-only project AVD on `emulator-5554`, with connectivity on
  and the main app stopped. Build `cd android && ./gradlew --offline :data:assembleDebugAndroidTest`.
  From the repo root, `adb -s emulator-5554 install -r android/data/build/outputs/apk/androidTest/debug/data-debug-androidTest.apk`.
  Run the script, restore any changed emulator connectivity and `scripts/init --stop`.
  The test creates disposable credentials internally. No live project required.
- `python3 -B scripts/coach-eval/app_lab.py` — opt-in Repknot Home journey.
  Same prerequisites as `android_transport.py`, except no test APK is needed.
  Use only a disposable read-only project AVD on `emulator-5554`. Force-stop
  the ordinary app before enabling emulator connectivity; restore the original
  connectivity and run `scripts/init --stop` afterwards. The harness requires
  the lab package to be absent. It builds `:app:assembleCoachLab` offline with
  a temporary port, installs and removes only the lab package in each case,
  and shuts down the disposable gateway, Auth, API and database. No passwords
  or endpoint arguments are required. Do not install the lab on a phone.
- `scripts/coach-export [dir]` — read-only JSON snapshot of the owner's data for the separate
  coach workspace `../health` (its `./refresh` calls this).
- `scripts/delegate <task-file> [feedback]` — run a task through the worker model;
  logs go to the ignored `.delegate-logs/` and are deleted after 30 days.
- `scripts/install-hooks` — enable the privacy gates for this clone (once).
- `scripts/privacy-check --staged|--revs <range>|--history` — the pattern check by hand.
- `scripts/push-gate --revs <range>` — the full pre-push gate without pushing, e.g.
  `--revs HEAD --not --remotes` before a first publish.
- `scripts/change-review [base]` — pre-push regression review of `origin/main..HEAD` by another
  model into `docs/reviews/push/`; the lead triages before asking to push (ADR 008).
- `scripts/review-due` — says whether a change review or the weekly review is due (advisory).
- `scripts/weekly-review` — weekly fresh-eyes review by another model into `docs/reviews/`;
  the lead triages each finding there ([review decisions](decisions/review-and-evidence.md)).
