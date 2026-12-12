"""Explicit opt-in synthetic trial. Adapters return one text response and usage as JSON."""
import argparse
import json
from pathlib import Path
import subprocess
import tempfile
import time

from evaluate import EXPECTED, evaluate, fixtures, prompt, validate


def ask(adapter, question):
    start = time.monotonic()
    usage = None
    try:
        with tempfile.TemporaryDirectory() as scratch:
            result = subprocess.run(["agent-pane", "coach-trial", "timeout", "-k", "5", "90",
                                     str(adapter), question], cwd=scratch, text=True, capture_output=True)
        if result.returncode:
            print("adapter exit", result.returncode)
            return None
        data = json.loads(result.stdout)
        if not isinstance(data, dict) or not isinstance(data.get("text"), str):
            return None
        usage = data.get("tokens")
        return data["text"]
    except (ValueError, OSError):
        return None
    finally:
        print(f"{time.monotonic() - start:.1f}s, tokens={usage if type(usage) is int else 'unknown'}",
              flush=True)


def score(results):
    return {k for k, v in results.items() if v.error or v.choice != EXPECTED[k]}


def challenge(cases, reviewer):
    """Separate stress test. Deliberately flawed proposals never enter the normal pipeline."""
    question = prompt(cases)
    blind = validate(cases, reviewer(question))
    # A and B miss exceptions. D confuses visits with muscle frequency. C and E are controls.
    seeded = {"A": "HOLD", "B": "HOLD", "C": "GATHER", "D": "DISCUSS", "E": "DISCUSS"}
    proposed = " ".join(f"{k}={v}" for k, v in seeded.items())
    prior = " ".join(f"{k}={v.choice if not v.error else 'ABSTAIN'}" for k, v in blind.items())
    critique = validate(cases, reviewer(
        question + "\nEvaluate these proposals against keeping the plan. A emphasizes the improving "
        "exercise. B emphasizes the longer trend. D assumes fewer trips are equivalent based on R1. "
        "E cites availability. Return the same format.\nPrimary: " + proposed + "\nBlind: " + prior))
    seeded_errors = {k for k in seeded if seeded[k] != EXPECTED[k]}
    print("seeded mistakes", len(seeded_errors), "blind mismatches", len(score(blind)),
          "corrected by critique", len(seeded_errors - score(critique)),
          "controls lost", len(score(critique) - seeded_errors))
    return not score(blind) and not score(critique)


def report(stages):
    for label, results in zip(("alone", "blind", "critique", "reviewed"), stages):
        print(label, " ".join(f"{k}={v.error or v.choice}" for k, v in results.items()))
        print("  mismatches", len(score(results)),
              "unsupported", sum(v.error in {"unsupported or missing evidence", "invalid references"} for v in results.values()),
              "unnecessary changes", sum(v.error == "unjustified change" for v in results.values()),
              "missed exceptions", len(score(results) & {"A", "B", "C"}))
    before, after = score(stages[0]), score(stages[-1])
    print("corrected by critique", len(before - score(stages[2])),
          "introduced by critique", len(score(stages[2]) - before),
          "deferred", sum(bool(v.error) for v in stages[-1].values()))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--challenge", action="store_true")
    parser.add_argument("primary", type=Path)
    parser.add_argument("reviewer", type=Path)
    args = parser.parse_args()
    primary, reviewer = args.primary.resolve(), args.reviewer.resolve()
    if primary == reviewer:
        parser.error("Use separate primary and reviewer adapters")
    if args.challenge:
        raise SystemExit(int(not challenge(fixtures(), lambda q: ask(reviewer, q))))
    stages = evaluate(fixtures(), lambda q: ask(primary, q), lambda q: ask(reviewer, q))
    report(stages)
    raise SystemExit(int(bool(score(stages[-1]))))
