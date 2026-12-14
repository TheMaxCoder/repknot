import unittest
from evaluate import EXPECTED, OPTIONS, Verdict, evaluate, fixtures, prompt, validate


class Trial(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.cases = fixtures()
        facts = [row for rows in cls.cases.values() for row in rows]
        cls.good = "\n".join(facts + [
            "|".join((k, choice, *OPTIONS[choice], "R1,R2" if k in "DE" else "NONE"))
            for k, choice in EXPECTED.items()
        ])

    def test_projection(self):
        self.assertIn("A|1|FLAT_RUN|SAME|SAME|4|21|NONE", self.cases["A"])
        self.assertEqual(["B|1|DOWN|WORSE|BETTER|3|14|NONE"], self.cases["B"])
        self.assertNotIn("exercise-", prompt(self.cases))
        self.assertNotIn("sample-", prompt(self.cases))

    def test_blind_then_critique(self):
        questions = []
        def adapter(question):
            questions.append(question)
            return self.good
        *_, final = evaluate(self.cases, adapter, adapter)
        self.assertEqual(questions[0], questions[1])
        self.assertIn("Primary: A=INVESTIGATE", questions[2])
        self.assertEqual({k: Verdict(v) for k, v in EXPECTED.items()}, final)

    def test_abstentions(self):
        for invalid in (None, "", "refused", self.good + "\nexecute", "x" * 4097):
            for responses in ([invalid, self.good, self.good], [self.good, invalid, self.good],
                              [self.good, self.good, invalid]):
                replies = iter(responses)
                fake = lambda _: next(replies)
                *_, final = evaluate(self.cases, fake, fake)
                self.assertTrue(all(v.choice == "HOLD" and v.error for v in final.values()))

    def test_exact_claims(self):
        for key, old, new in [
            ("A", self.cases["A"][0] + "\n", ""), ("A", "|4|21|", "|4|99|"),
            ("B", "WORSE|BETTER", "WORSE|WORSE"), ("C", "MISSING_TIME", "NONE"),
            ("D", "R1,R2", "R1,R3"), ("E", "OWNER_REVIEW", "APPLY"),
            ("D", "HOLD|NO_CLEAR_GAIN|NEXT_WEEK", "DISCUSS|OUTCOME_UNKNOWN|OWNER_REVIEW"),
        ]:
            result = validate(self.cases, self.good.replace(old, new))[key]
            self.assertEqual("HOLD", result.choice)
            self.assertTrue(result.error)
        self.assertTrue(validate(self.cases, self.good + "\n" + self.good)["E"].error)

    def test_disagreement_never_authorizes_change(self):
        dissent = self.good.replace("DISCUSS|OUTCOME_UNKNOWN|OWNER_REVIEW", "HOLD|NO_CLEAR_GAIN|NEXT_WEEK")
        *_, final = evaluate(self.cases, lambda _: self.good, lambda _: dissent)
        self.assertEqual(Verdict("HOLD", "disagreement"), final["E"])
        self.assertEqual(Verdict("INVESTIGATE"), final["A"])

    def test_seeded_errors_and_valid_controls(self):
        import contextlib
        import io
        from trial import challenge
        log = io.StringIO()
        with contextlib.redirect_stdout(log):
            self.assertTrue(challenge(self.cases, lambda _: self.good))
            self.assertFalse(challenge(self.cases, lambda _: None))
        self.assertIn("corrected by critique 3 controls lost 0", log.getvalue())
        self.assertIn("corrected by critique 0 controls lost 2", log.getvalue())

    def test_adapter_without_optional_pane_launcher(self):
        from pathlib import Path
        from shutil import which
        from tempfile import TemporaryDirectory
        from unittest.mock import patch
        from trial import ask
        with TemporaryDirectory() as directory:
            adapter = Path(directory) / "adapter"
            adapter.write_text("#!/bin/sh\nprintf '%s\\n' '{\"text\":\"ok\",\"tokens\":1}'\n")
            adapter.chmod(0o700)
            (adapter.parent / "timeout").symlink_to(which("timeout"))
            with patch.dict("os.environ", PATH=directory):
                self.assertEqual("ok", ask(adapter, "synthetic"))

    def test_timeout_and_malformed_adapter_reply(self):
        import subprocess
        from unittest.mock import patch
        from trial import ask
        for code, output in [(124, ""), (0, "garbage"), (0, '{"text":42}')]:
            with patch("trial.subprocess.run", return_value=subprocess.CompletedProcess([], code, output)):
                self.assertIsNone(ask("fake", "test"))
