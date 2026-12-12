"""Run the actual Deno projections on invented nested rows, then the Python v1 replay."""
from copy import deepcopy
from datetime import date
import json
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

from assessment import Guidance, Snapshot, assess
from evidence import _window, focuses


HERE = Path(__file__).resolve().parent
RESOURCES = HERE.parents[1] / "android/data/src/test/resources"
DAY = date(2025, 3, 9)


def project(*cases):
    # No filesystem, environment or network grants. Only test data enters stdin.
    result = subprocess.run(["deno", "run", "--cached-only", "--no-prompt", "refresh-replay.ts"],
                            cwd=HERE, input=json.dumps(cases), text=True, stdout=subprocess.PIPE, timeout=15, check=True)
    return json.loads(result.stdout)


def batch():
    sessions = json.loads((RESOURCES / "coach-sessions-v1.json").read_text())
    for s in sessions:
        s.update(user_id="owner", notes="session marker", session_exercises=s.pop("exercises"))
        for e in s["session_exercises"]:
            e.update(user_id="owner", session_id=s["id"], notes="exercise marker", exercise_name="Same label",
                     planned_sets=e.get("planned_sets"), session_sets=e.pop("sets"))
            for t in e["session_sets"]:
                t.update(user_id="owner", session_id=s["id"], session_exercise_id=e["id"], notes="set marker")
                for key in ("load", "reps", "duration_s", "rir"):
                    t.setdefault(key, None)
    # Independent of the rows under test: dropping a child must not also shrink the expected count.
    inventory = dict(owner="owner", sessions=[
        dict(id=key, revision=revision, exercises=[dict(id=prefix + str(i), sets=n)
                                                  for i, n in enumerate((2, 1, 1), 1)])
        for key, revision, prefix in [("prior", 1, "a"), ("latest", 2, "b")]])
    return dict(owner="owner", rows=sessions, before=inventory, after=deepcopy(inventory))


class RefreshTest(unittest.TestCase):
    def test_compact_format_and_refresh_handoff(self):
        with tempfile.TemporaryDirectory() as scratch:
            subprocess.run(["deno", "test", "--cached-only", "--no-prompt", f"--allow-read={scratch}",
                            f"--allow-write={scratch}", "../coach-sessions_test.ts", "handoff_test.ts"],
                           cwd=HERE, env=dict(os.environ, TMPDIR=scratch), timeout=30, check=True)

    def test_one_read_reproduces_wire_frame_without_name_matching(self):
        views, = project(batch())
        health = views["health"]
        self.assertEqual("session marker", health[0]["notes"])
        self.assertEqual(["Same label"] * 3, [e["name"] for e in health[0]["exercises"]])
        self.assertNotIn("revision", health[0])
        self.assertNotIn("exercise_id", health[0]["exercises"][0])
        rows = views["evidence"]
        for s in rows:
            self.assertEqual(set(s), {"id", "performed_on", "number", "revision", "light", "exercises"})
            for e in s["exercises"]:
                self.assertEqual(set(e), {"exercise_id", "position", "planned_sets", "sets"})
                for t in e["sets"]:
                    self.assertEqual(set(t), {"position", "unit", "load", "reps", "duration_s", "rir"})
        frame = json.loads((RESOURCES / "coach-v1.jsonl").read_text().splitlines()[0])
        self.assertEqual(frame["request"]["revision"], _window(rows, DAY)[0])
        choices = focuses(rows, owner="owner", through=DAY, request=frame["request"], now=110)
        self.assertIn(frame["focus"], choices)
        self.assertEqual(3, len(choices))
        guidance = Guidance("Only show the requested comparison", "Maintain performance",
                            {"row": "Requested comparison"})
        snapshot = Snapshot("owner", DAY, frame["request"], rows, guidance, now=110)
        self.assertEqual(frame, json.loads(assess(lambda: snapshot, lambda _: "SHOW 3")))

    def test_refuse_cross_owner_or_partial_reads(self):
        cases = {}

        def case(name):
            cases[name] = batch()
            return cases[name]

        def session(name):
            return case(name)["rows"][0]

        def exercise(name):
            return session(name)["session_exercises"][1]

        def first_set(name):
            return exercise(name)["session_sets"][0]

        case("owner")["owner"] = "other"
        for side in ("before", "after"):
            case(side)[side]["owner"] = "other"
        session("session")["user_id"] = "other"
        exercise("exercise")["user_id"] = "other"
        first_set("set")["user_id"] = "other"
        first_set("parent")["session_exercise_id"] = "b3"
        for field in ("id", "position"):
            first, second = exercise("duplicate " + field)["session_sets"]
            first[field] = second[field]
        case("page")["rows"].pop()
        session("nested")["session_exercises"].pop()
        exercise("sets")["session_sets"].pop()
        del session("revision")["revision"]
        unsafe = case("unsafe revision")
        unsafe["rows"][0]["revision"] = 2**53
        for side in ("before", "after"):
            unsafe[side]["sessions"][1]["revision"] = 2**53
        del exercise("missing id")["exercise_id"]
        del first_set("missing column")["rir"]
        case("drift")["after"]["sessions"][1]["revision"] += 1
        for key, output in zip(cases, project(*cases.values()), strict=True):
            self.assertIsNone(output, key)

    def test_correction_changes_both_views_and_blocks_old_request(self):
        corrected = batch()
        s = corrected["rows"][0]
        s["session_exercises"][1]["session_sets"][0]["reps"] = 2
        s["revision"] += 1
        for side in ("before", "after"):
            corrected[side]["sessions"][1]["revision"] += 1
        original, changed = project(batch(), corrected)
        self.assertNotEqual(original["health"], changed["health"])
        request = json.loads((RESOURCES / "coach-v1.jsonl").read_text().splitlines()[0])["request"]
        rows = changed["evidence"]
        self.assertEqual([], focuses(rows, owner="owner", through=DAY, request=request, now=110))
        request["revision"] = _window(rows, DAY)[0]
        choices = focuses(rows, owner="owner", through=DAY, request=request, now=110)
        self.assertEqual("DOWN", next(f["signal"] for f in choices if f["exercise"] == "row"))
