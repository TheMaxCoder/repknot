"""Synthetic server rows only. The fixed frame's digest is also checked by Android."""
from copy import deepcopy
from datetime import date, timedelta
import json
from pathlib import Path
import unittest

from evidence import _window, focuses


RESOURCES = Path(__file__).resolve().parents[2] / "android/data/src/test/resources"
DAY = date(2025, 3, 9)


class EvidenceTest(unittest.TestCase):
    def setUp(self):
        self.rows = json.loads((RESOURCES / "coach-sessions-v1.json").read_text())
        self.latest, self.prior = self.rows
        self.request = json.loads((RESOURCES / "coach-v1.jsonl").read_text().splitlines()[0])["request"]

    def choices(self, *, through=DAY, now=110, **changes):
        return focuses(self.rows, owner="owner", through=through, request=self.request | changes, now=now)

    def current(self):
        # Rebind after a simulated server edit, separate from stale-request checks.
        digest, _ = _window(self.rows, DAY)
        return {item["exercise"]: item for item in self.choices(revision=digest)}

    def test_shared_projection_in_either_order(self):
        for _ in range(2):
            self.assertEqual(self.choices(), [
                dict(exercise=name, unit=unit, signal=signal, sessions=["prior", "latest"])
                for name, unit, signal in [("hang", "BODYWEIGHT", "DOWN"),
                                           ("press", "LB", "HOLD"), ("row", "KG", "UP")]])
            self.rows.reverse()

    def test_request_scope_and_expiry(self):
        for change in (dict(account="other"), dict(workout="prior"), dict(version=2), dict(version=True),
                       dict(issued=100.5), dict(requestId=" "),
                       dict(now=99), dict(now=200), dict(expires=700000), dict(through=DAY + timedelta(days=1))):
            self.assertEqual([], self.choices(**change))

    def test_invalid_or_stale_revisions(self):
        del self.prior["revision"]
        self.assertEqual([], self.choices())
        for revision in (None, True, "1", 1.0, 0, -1, 2**63, 2):
            self.prior["revision"] = revision
            self.assertEqual([], self.choices())
        self.assertEqual(3, len(self.current()))
        self.prior["revision"] = 1
        self.latest["revision"] = 1
        self.assertEqual([], self.choices())
        self.latest["revision"] = 2
        self.rows.pop()
        self.assertEqual([], self.choices())
        self.rows.append(self.latest)
        self.assertEqual([], self.choices())

    def test_window_includes_noncontributing_sessions(self):
        extra = dict(self.prior, id="extra", light=True)
        self.rows.append(extra)
        for age in (-1, 28, 27, 0):
            extra["performed_on"] = (DAY - timedelta(days=age)).isoformat()
            self.assertEqual(3 if age in (-1, 28) else 0, len(self.choices()))
        extra["performed_on"] = "invalid"
        self.assertEqual([], self.choices())

    def test_workout_must_be_in_the_inclusive_week(self):
        self.rows = [self.latest]
        self.latest["performed_on"] = (DAY - timedelta(days=6)).isoformat()
        self.assertEqual(3, len(self.current()))
        self.latest["performed_on"] = (DAY - timedelta(days=7)).isoformat()
        self.assertEqual({}, self.current())

    def test_same_day_requires_unambiguous_session_numbers(self):
        self.prior.update(performed_on=DAY.isoformat(), revision=3, number=self.latest["number"])
        self.assertEqual({}, self.current())
        self.prior["number"] -= 1
        self.assertEqual("UP", self.current()["row"]["signal"])
        self.prior["number"] += 2
        self.assertEqual({}, self.current())

    def test_incomplete_units_and_missing_effort(self):
        self.latest["revision"] += 1
        press, row, hang = self.latest["exercises"]
        del press["sets"][0]["rir"]
        row["planned_sets"] = 3
        self.assertEqual("UP", self.current()["press"]["signal"])
        self.assertNotIn("row", self.current())
        hang["sets"][0]["unit"] = "unknown"
        self.assertEqual({}, self.current())

    def test_top_load_and_set_count_must_match(self):
        self.prior["revision"] += 1
        sets = self.prior["exercises"][0]["sets"]
        for load in (23, 24):
            sets[0]["load"] = load
            self.assertEqual("INSUFFICIENT", self.current()["row"]["signal"])

    def test_flat_run_and_gap_cutoff(self):
        self.rows = [dict(deepcopy(self.latest), id=key, performed_on=(DAY - timedelta(days=age)).isoformat())
                     for key, age in [("latest", 0), ("a", 7), ("b", 14), ("c", 21)]]
        self.assertEqual("FLAT_RUN", self.current()["row"]["signal"])
        self.rows.pop(1)
        self.assertEqual(["latest"], self.current()["row"]["sessions"])
        self.rows[1]["performed_on"] = (DAY - timedelta(days=13)).isoformat()
        self.assertEqual("HOLD", self.current()["row"]["signal"])
