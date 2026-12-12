"""Synthetic Health context and a closed observation menu, without a real provider."""
from dataclasses import replace
from datetime import date, timedelta
import json
from pathlib import Path
import subprocess
import unittest
from urllib.parse import quote

from assessment import Guidance, Snapshot, assess


RESOURCES = Path(__file__).resolve().parents[2] / "android/data/src/test/resources"


class AssessmentTest(unittest.TestCase):
    def setUp(self):
        self.frame = (RESOURCES / "coach-v1.jsonl").read_text().splitlines()[0]
        self.snapshot = Snapshot(
            "owner", date(2025, 3, 9), json.loads(self.frame)["request"],
            json.loads((RESOURCES / "coach-sessions-v1.json").read_text()),
            Guidance("Do not prescribe changes", "Maintain performance",
                     {"row": "Review this comparison", "unrelated": "Do not include"}), 110)

    def test_adapter_sees_scoped_context_not_delivery_or_private_fields(self):
        self.snapshot.sessions[0]["notes"] = "Not part of the packet"
        packets = []
        result = assess(lambda: self.snapshot, lambda text: packets.append(json.loads(text)) or "SHOW 3")
        self.assertEqual(self.frame, result)
        self.assertEqual([dict(
            context=dict(instructions="Do not prescribe changes", goal="Maintain performance"),
            observations=[dict(choice=1, signal="DOWN", exposures=2), dict(choice=2, signal="HOLD", exposures=2),
                          dict(choice=3, signal="UP", exposures=2, context="Review this comparison")],
            reply="QUIET or SHOW <choice>. Select at most one observation. No actions.")], packets)

    def test_ignore_commands_and_accept_silence(self):
        for answer in (None, "QUIET", "SHOW 0", "SHOW 4", "SHOW 1\nSHOW 2", "SHOW 1\nPUBLISH", "SAVE",
                       "PUBLISH", "SHOW 03", self.frame, {"action": "retain"}):
            self.assertIsNone(assess(lambda: self.snapshot, lambda _: answer))

    def test_invalid_inputs_never_reach_the_assessor(self):
        s = self.snapshot
        for invalid in (None, replace(s, owner="other"), replace(s, now=200), replace(s, sessions=[]),
                        replace(s, request=s.request | {"command": "publish"}),
                        replace(s, guidance=Guidance("", "Example"))):
            self.assertIsNone(assess(lambda: invalid, lambda _: self.fail("called assessor")))

    def test_recheck_after_wait_and_discard_even_if_sessions_are_unchanged(self):
        s = self.snapshot
        for changed in (None, replace(s, owner="other"), replace(s, now=200),
                        replace(s, through=s.through + timedelta(days=1)),
                        replace(s, request=s.request | {"requestId": "replacement"}),
                        replace(s, guidance=replace(s.guidance, goal="New goal")),
                        replace(s, guidance=replace(s.guidance, exercise_context={}))):
            reads = iter([s, changed])
            self.assertIsNone(assess(lambda: next(reads), lambda _: "SHOW 3"))
        reads = iter([s, replace(s, now=115)])
        self.assertEqual(self.frame, assess(lambda: next(reads), lambda _: "SHOW 3"))

    def test_in_place_correction_and_timeout(self):
        def correct(_):
            self.snapshot.sessions[0]["revision"] += 1
            return "SHOW 3"

        def timeout(_):
            raise TimeoutError

        self.assertIsNone(assess(lambda: self.snapshot, timeout))
        self.assertIsNone(assess(lambda: self.snapshot, correct))

    def test_synthetic_adapter_has_no_write_or_publisher_permissions(self):
        # Exercise the isolated test process, not a real CLI or a personal workspace.
        script = """
        const packet = await new Response(Deno.stdin.readable).json();
        for (const name of ['read', 'write', 'net', 'env', 'run', 'ffi']) {
          const permission = await Deno.permissions.request({name});
          if (permission.state !== 'denied') throw Error('unexpected grant');
        }
        console.log(`SHOW ${packet.observations[0].choice}\\nPUBLISH`);
        """

        replies = []

        def ask(packet):
            run = subprocess.run(["deno", "run", "--cached-only", "--no-prompt", "--deny-read", "--deny-write",
                                  "--deny-net", "--deny-env", "--deny-run", "--deny-ffi",
                                  "data:application/javascript," + quote(script)],
                                 input=packet, text=True, stdout=subprocess.PIPE, timeout=10, check=True)
            replies.append(run.stdout.strip())
            return replies[-1]

        self.assertIsNone(assess(lambda: self.snapshot, ask))
        self.assertEqual(["SHOW 1\nPUBLISH"], replies)
