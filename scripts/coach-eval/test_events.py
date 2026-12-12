from datetime import date
from pathlib import Path
import tempfile
import unittest

from events import Events
from memory import Memory


class EventsTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.path = Path(folder.name) / "synthetic.db"
        self.store = Memory(self.path)
        self.addCleanup(self.store.close)
        self.store.record("session", "fact", "record", "invented workout")
        self.store.record("week", "fact", "record", "invented week")
        self.store.record("experiment", "followup", "coach", "check order", sources={"session": 1})
        self.jobs = Events(self.store)

    def test_sleep_restart_and_duplicate_workout_delivery(self):
        self.jobs.workout("session", 1, due=10)
        self.jobs.workout("session", 1, due=11)
        self.jobs.followup("experiment", 1, due=30)
        self.assertIsNone(self.jobs.claim(now=9))
        job = self.jobs.claim(now=10)
        self.assertEqual("workout", job.kind)
        self.assertTrue(self.jobs.finish(job, "hold", now=11))
        self.assertFalse(self.jobs.finish(job, "duplicate", now=12))
        self.jobs.workout("session", 1, due=13)
        self.assertIsNone(self.jobs.claim(now=29))
        self.store.close()
        reopened = Memory(self.path)
        self.addCleanup(reopened.close)
        jobs = Events(reopened)
        follow = jobs.claim(now=1000)
        self.assertEqual("followup", follow.kind)
        self.assertTrue(jobs.finish(follow, "check", now=1001))
        self.assertEqual(["hold", "check"], jobs.results())
        self.assertIsNone(jobs.claim(now=2000))

    def test_lost_worker_and_late_completion(self):
        self.jobs.workout("session", 1, due=0)
        old = self.jobs.claim(now=0)
        second = Memory(self.path)
        self.addCleanup(second.close)
        jobs = Events(second)
        self.assertIsNone(jobs.claim(now=1))
        fresh = jobs.claim(now=500)
        self.assertFalse(self.jobs.finish(old, "late", now=501))
        self.assertTrue(jobs.finish(fresh, "valid", now=502))
        self.assertEqual(["valid"], self.jobs.results())

    def test_correction_hides_results_and_invalidates_pending_followups(self):
        self.jobs.workout("session", 1, due=1)
        self.jobs.followup("experiment", 1, due=3)
        self.jobs.finish(self.jobs.claim(now=1), "obsolete", now=2)
        self.store.record("session", "fact", "record", "updated", expected=1)
        self.assertEqual([], self.jobs.results())
        self.assertIsNone(self.jobs.claim(now=3))
        self.jobs.workout("session", 2, due=4)
        self.jobs.workout("session", 1, due=3)
        fresh = self.jobs.claim(now=4)
        self.assertEqual(2, fresh.revision)
        self.assertTrue(self.jobs.finish(fresh, "current", now=5))
        self.assertEqual(["current"], self.jobs.results())

    def test_forgotten_and_replaced_inputs_block_in_flight_results(self):
        self.jobs.workout("session", 1, due=1)
        old = self.jobs.claim(now=1)
        self.store.record("session", "fact", "record", "updated", expected=1)
        self.assertFalse(self.jobs.finish(old, "obsolete", now=2))
        self.jobs.workout("session", 2, due=3)
        fresh = self.jobs.claim(now=3)
        self.store.forget("session", expected=2)
        self.assertFalse(self.jobs.finish(fresh, "obsolete", now=4))
        self.assertEqual([], self.jobs.results())

    def test_quiet_week_crossing_year_boundary_alerts_once_despite_revision(self):
        for i, day in enumerate(("2025-12-31", "2026-01-01", "2026-01-05"), 1):
            if i > 1:
                self.store.record("week", "fact", "record", f"snapshot {i}", expected=i - 1)
            self.jobs.weekly("week", i, date.fromisoformat(day), due=0)
            self.assertTrue(self.jobs.finish(self.jobs.claim(now=1), "quiet", now=2))
        self.assertEqual(["2026-W01", "2026-W02"], self.jobs.alerts())

    def test_expired_result_is_rejected_even_before_reclaim(self):
        self.jobs.workout("session", 1, due=0)
        worker = self.jobs.claim(now=0)
        self.assertFalse(self.jobs.finish(worker, "expired", now=120))
        retry = self.jobs.claim(now=120)
        self.assertEqual(worker.attempt + 1, retry.attempt)
        self.assertTrue(self.jobs.finish(retry, "retried", now=121))

    def test_same_week_duplicate_sources_and_restarts(self):
        day = date(2026, 1, 2)
        self.jobs.weekly("week", 1, day, due=1)
        first = self.jobs.claim(now=1)
        self.jobs.weekly("week", 1, day, due=2)
        self.assertIsNone(self.jobs.claim(now=3))
        self.assertTrue(self.jobs.finish(first, "quiet", now=4))
        self.store.record("another", "fact", "record", "alternate summary")
        self.jobs.weekly("another", 1, day, due=5)
        second = Memory(self.path)
        self.addCleanup(second.close)
        restarted = Events(second)
        self.assertTrue(restarted.finish(restarted.claim(now=6), "quiet", now=7))
        self.assertEqual(["2026-W01"], restarted.alerts())
