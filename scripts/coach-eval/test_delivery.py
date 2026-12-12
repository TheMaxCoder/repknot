"""Synthetic laptop job and Android receiver must agree on both wire frames."""
from datetime import date
import json
from pathlib import Path
import tempfile
import unittest

from assessment import Guidance, Snapshot, assess
from evidence import _window
from events import Events
from memory import Memory


FRAMES = Path(__file__).resolve().parents[2] / "android/data/src/test/resources/coach-v1.jsonl"


class DeliveryTest(unittest.TestCase):
    def test_job_to_receiver_and_correction(self):
        proposal, receipt = FRAMES.read_text().splitlines()
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "workspace.db"
            store = Memory(path)
            try:
                store.record("snapshot", "fact", "record", "invented evidence")
                events = Events(store)
                events.workout("snapshot", 1, due=100)
                job = events.claim(now=100)
                sessions = json.loads(FRAMES.with_name("coach-sessions-v1.json").read_text())
                day = date(2025, 3, 9)
                digest, _ = _window(sessions, day)
                request = dict(version=1, account="owner", workout="latest", revision=digest,
                               requestId="ticket", issued=100, expires=200)
                guidance = Guidance("Surface the requested comparison only.", "Maintain performance",
                                    {"row": "Requested comparison"})
                snapshot = Snapshot("owner", day, request, sessions, guidance, now=110)

                def select(packet):
                    for item in json.loads(packet)["observations"]:
                        if item.get("context") == "Requested comparison":
                            return f"SHOW {item['choice']}"
                    return "QUIET"

                frame = assess(lambda: snapshot, select)
                self.assertEqual(proposal, frame)
                self.assertTrue(events.finish(job, frame, now=110))
            finally:
                store.close()

            reopened = Memory(path)
            try:
                events = Events(reopened)
                self.assertEqual([proposal], events.results())
                self.assertEqual({"request": request, "receipt": "RECEIVED"}, json.loads(receipt))
                reopened.record("snapshot", "fact", "record", "corrected", expected=1)
                self.assertEqual([], events.results())
                self.assertFalse(events.finish(job, frame, now=115))
            finally:
                reopened.close()
