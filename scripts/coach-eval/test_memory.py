import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

from memory import Memory, Stale


class MemoryTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.path = Path(folder.name) / "synthetic.db"
        self.store = Memory(self.path)
        self.addCleanup(self.store.close)

    def test_restart_correction_forgetting_and_transitive_invalidation(self):
        db = self.store
        db.record("cue", "preference", "owner", "long explanations")
        db.record("day", "report", "owner", "extra day")
        db.record("chat", "message", "coach", "extra day with long explanations",
                  sources={"day": 1, "cue": 1})
        db.record("digest", "summary", "coach", "old summary", sources={"chat": 1})
        db.record("cue", "preference", "owner", "short cues", expected=1)
        db.forget("day", expected=1)
        with self.assertRaises(Stale):
            db.record("day", "report", "owner", "extra day")
        with self.assertRaises(Stale):
            db.record("digest", "summary", "coach", "old summary", sources={"chat": 1})
        with self.assertRaises(Stale):
            db.record("echo", "summary", "coach", "old summary", sources={"cue": 1})
        with self.assertRaises(Stale):
            db.record("cue", "preference", "owner", "long explanations", expected=1)
        data = subprocess.check_output([sys.executable, "-B", "-c",
            "from memory import Memory; import sys; print(Memory(sys.argv[1]).context())",
            str(self.path)], cwd=Path(__file__).parent)
        self.assertEqual({"cue": {"kind": "preference", "origin": "owner",
            "revision": 2, "value": "short cues", "sources": {}}}, json.loads(data))

    def test_derived_context_cannot_overwrite_owner_facts(self):
        db = self.store
        db.record("goal", "preference", "owner", "steady")
        with self.assertRaises(ValueError):
            db.record("goal", "summary", "coach", "change", expected=1, sources={"goal": 1})
        with self.assertRaises(ValueError):
            db.record("goal", "preference", "coach", "change", expected=1)
        with self.assertRaises(ValueError):
            db.record("summary", "summary", "coach", "unsupported")
        db.record("idea", "hypothesis", "coach", "possible", sources={"goal": 1})
        self.assertEqual("hypothesis", json.loads(db.context())["idea"]["kind"])
        self.assertEqual("steady", json.loads(db.context())["goal"]["value"])

    def test_cycles_and_parallel_stale_updates_fail_atomically(self):
        db = self.store
        other = Memory(self.path)
        self.addCleanup(other.close)
        db.record("a", "fact", "record", "v1")
        db.record("b", "summary", "coach", "note", sources={"a": 1})
        db.record("c", "summary", "coach", "digest", sources={"b": 1})
        original = db.context()
        with self.assertRaises(ValueError):
            db.record("b", "summary", "coach", "cycle", expected=1, sources={"c": 1})
        self.assertEqual(original, db.context())
        db.record("a", "fact", "record", "v2", expected=1)
        with self.assertRaises(Stale):
            other.forget("a", expected=1)
        self.assertEqual(["a"], list(json.loads(other.context())))

    def test_handoff(self):
        from continuity import replay
        def resume(question):
            self.assertIn("BRIEF", question)
            self.assertNotIn("PARAGRAPH", question)
            self.assertNotIn("SUNDIAL", question)
            self.assertIn('"sources": {"experiment": 1}', question)
            return "COBALT|TWO|BRIEF|NONE|OPEN"
        self.assertTrue(replay(lambda _: "COBALT", resume))
        self.assertFalse(replay(lambda _: None, resume))
        self.assertFalse(replay(lambda _: "COBALT", lambda _: "COBALT|TWO|PARAGRAPH|SUNDIAL|OPEN"))
