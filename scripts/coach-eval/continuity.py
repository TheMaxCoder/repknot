"""Cross-process coaching handoff. Only a temporary, invented workspace is accepted."""
import argparse
from pathlib import Path
import subprocess
import sys
import tempfile

from memory import Memory
from trial import ask


def snapshot(path):
    # A new interpreter sees the workspace only, never a provider session or prior prompt.
    return subprocess.check_output([
        sys.executable, "-B", "-c",
        "from memory import Memory; import sys; print(Memory(sys.argv[1]).context())",
        str(path),
    ], cwd=Path(__file__).parent, text=True).strip()


def replay(first, second):
    with tempfile.TemporaryDirectory() as directory:
        path = Path(directory) / "trial.db"
        store = Memory(path)
        try:
            store.record("order", "fact", "record", "Amber came before Cobalt in both samples")
            store.record("format", "preference", "owner", "PARAGRAPH")
            store.record("optional", "report", "owner", "SUNDIAL")
            store.record("message", "message", "owner", "Compare moving Cobalt earlier on the next two runs")
            store.record("summary", "summary", "coach", "PARAGRAPH SUNDIAL",
                         sources={"format": 1, "optional": 1})
            answer = first("Synthetic replay. Identify which exercise the owner wants to move earlier. "
                           "Return only the exercise name in uppercase.\n" + snapshot(path))
            if not answer or answer.strip() != "COBALT":
                return False
            store.record("experiment", "decision", "coach", f"OPEN: move {answer.strip()} earlier",
                         sources={"order": 1, "message": 1})
            store.record("check", "followup", "coach", "Compare after TWO runs", sources={"experiment": 1})
            store.record("format", "preference", "owner", "BRIEF", expected=1)
            store.forget("optional", expected=1)
        finally:
            store.close()

        packet = snapshot(path)
        if any(word in packet for word in ("SUNDIAL", "PARAGRAPH", "summary", "optional")):
            raise RuntimeError("Stale context")
        answer = second("Resume this synthetic workspace. Return one uppercase line separated by pipes: "
                        "exercise to move earlier|number of runs in words|preferred format|"
                        "optional report value (NONE if absent)|experiment status. No other text.\n" + packet)
        return bool(answer and answer.strip() == "COBALT|TWO|BRIEF|NONE|OPEN")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("first", type=Path)
    parser.add_argument("second", type=Path)
    args = parser.parse_args()
    if args.first.resolve() == args.second.resolve():
        parser.error("Select distinct adapters")
    ok = replay(lambda q: ask(args.first.resolve(), q), lambda q: ask(args.second.resolve(), q))
    print("Fresh workspace handoff:", "PASS" if ok else "FAIL")
    raise SystemExit(int(not ok))
