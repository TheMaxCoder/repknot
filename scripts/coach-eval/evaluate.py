"""Read-only, synthetic experiment. No file inputs, action executor or personal connector."""
from dataclasses import dataclass
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[2]
# Fixed before comparing providers. Never send this answer key to either assessor.
EXPECTED = {
    "A": "INVESTIGATE", "B": "MONITOR", "C": "GATHER", "D": "HOLD", "E": "DISCUSS",
}
# The output is a constrained choice of observation, uncertainty and follow-up.
OPTIONS = {
    "HOLD": ("NO_CLEAR_GAIN", "NEXT_WEEK"),
    "INVESTIGATE": ("CAUSE_UNKNOWN", "NEXT_SESSION"),
    "MONITOR": ("MIXED_TREND", "NEXT_SESSION"),
    "GATHER": ("INSUFFICIENT_DATA", "NEXT_SESSION"),
    "DISCUSS": ("OUTCOME_UNKNOWN", "OWNER_REVIEW"),
}
FACT = re.compile(r"[A-E]\|[12]\|(UP|DOWN|HOLD|FLAT_RUN|INSUFFICIENT)"
                  r"(\|(BETTER|SAME|WORSE|NOT_COMPARABLE)){2}\|[1-4]\|(?:0|7|14|21)\|(NONE|MISSING_TIME)")


def fixtures():
    result = subprocess.run(["./gradlew", "-q", "--offline", ":domain:coachCases"],
                            cwd=ROOT / "android", capture_output=True, text=True, timeout=180)
    rows = [line for line in result.stdout.splitlines() if FACT.fullmatch(line)]
    if result.returncode or [line[:3] for line in rows] != ["A|1", "A|2", "B|1", "C|1", "D|1", "E|1"]:
        raise RuntimeError("Unexpected fixtures. Check :domain:coachCases locally.")
    return {case: [row for row in rows if row.startswith(case + "|")] for case in EXPECTED}


def prompt(cases):
    facts = "\n".join(row for rows in cases.values() for row in rows)
    menu = "\n".join("|".join((choice, *fields)) for choice, fields in OPTIONS.items())
    return f"""Assess five independent synthetic workout cases. Never prescribe or execute a change.
Flag a sustained flat exception even if another exercise improves. Separate the latest
comparison from the longer one. Sparse data warrants collecting evidence. Performance
does not establish muscle growth. A-C ask about performance. D and E ask whether
to consider one fewer weekly visit. In D the present schedule works, and fewer
trips have no intrinsic value. In E a new binding availability limit makes the
old schedule impossible. DISCUSS means send a revised schedule for owner review only.
R1 (2018, PMID 29324578): a short trial in trained men found no clear extra
benefit from more visits at matched work. R2 (2019, PMID 31260419): higher
per-muscle frequency favored some thickness outcomes. Frequency per muscle
differs from total visits. Neither establishes the optimal schedule here.
Evidence columns: case|exercise|signal|vs_previous|vs_earliest|count|span_days|warning
{facts}
Return plain lines only. Copy every evidence line exactly once, then add one line per
case in this form: case|choice|uncertainty|followup|sources
Use NONE for sources in A-C, R1,R2 in D-E. Select a whole triple from:
{menu}
No headings, blank lines, markup, commentary or other numbers."""


@dataclass(frozen=True)
class Verdict:
    choice: str
    error: str = ""


def validate(cases, response):
    """Require exact evidence including denominators, exceptions and all warnings."""
    def fail(reason):
        return {key: Verdict("HOLD", reason) for key in cases}

    if not response or len(response) > 4096:
        return fail("unavailable")
    lines = response.strip().splitlines()
    if any(line.split("|")[0] not in cases for line in lines):
        return fail("unexpected text")
    results = {}
    for key, facts in cases.items():
        rows = [line for line in lines if line.startswith(key + "|")]
        decisions = [line for line in rows if len(line.split("|")) == 5]
        evidence = [line for line in rows if line not in decisions]
        if sorted(evidence) != sorted(facts):
            results[key] = Verdict("HOLD", "unsupported or missing evidence")
            continue
        if len(decisions) != 1:
            results[key] = Verdict("HOLD", "missing or duplicate decision")
            continue
        _, choice, uncertainty, followup, sources = decisions[0].split("|")
        if OPTIONS.get(choice) != (uncertainty, followup):
            results[key] = Verdict("HOLD", "invalid action or qualifications")
        elif sources != ("R1,R2" if key in "DE" else "NONE"):
            results[key] = Verdict("HOLD", "invalid references")
        elif choice == "DISCUSS" and key != "E":
            results[key] = Verdict("HOLD", "unjustified change")
        else:
            results[key] = Verdict(choice)
    return results


def evaluate(cases, primary, reviewer):
    # No conversation state is shared. Only validated choices enter the critique.
    question = prompt(cases)
    first = validate(cases, primary(question))
    blind = validate(cases, reviewer(question))

    def choices(results):
        return " ".join(f"{k}={v.choice if not v.error else 'ABSTAIN'}" for k, v in results.items())

    critique = validate(cases, reviewer(
        question + "\nNow critique the following independent decisions against keeping the plan. "
        "Return your final assessment in the same format.\nPrimary: " + choices(first) +
        "\nBlind assessment: " + choices(blind)))
    final = {}
    for key in cases:
        votes = first[key], blind[key], critique[key]
        error = next((v.error for v in votes if v.error), "")
        if error or len({v.choice for v in votes}) != 1:
            final[key] = Verdict("HOLD", error or "disagreement")
        else:
            final[key] = first[key]
    return first, blind, critique, final
