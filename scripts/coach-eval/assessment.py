"""Synthetic shadow assessment. No provider, filesystem, publisher or retention hooks."""
from dataclasses import dataclass
from datetime import date
import json

from evidence import focuses


@dataclass(frozen=True)
class Guidance:
    # Trusted host selects these excerpts under Health's rules, not the assessor.
    instructions: str
    goal: str
    # Optional approved, exercise-specific labels and decisions, keyed by stable exercise ID.
    exercise_context: dict[str, str] | None = None


@dataclass(frozen=True)
class Snapshot:
    owner: str
    through: date
    request: dict
    sessions: list
    guidance: Guidance
    now: int


def _prepare(snapshot):
    if snapshot is None:
        return None
    guidance = snapshot.guidance
    if not guidance.instructions.strip() or not guidance.goal.strip():
        return None
    choices = focuses(snapshot.sessions, owner=snapshot.owner, through=snapshot.through,
                      request=snapshot.request, now=snapshot.now)
    if not choices:
        return None
    fields = ("version", "account", "workout", "revision", "requestId", "issued", "expires")
    if set(snapshot.request) != set(fields):
        return None
    request = {key: snapshot.request[key] for key in fields}
    context = dict(instructions=guidance.instructions, goal=guidance.goal)
    menu = []
    for i, finding in enumerate(choices, 1):
        item = dict(choice=i, signal=finding["signal"], exposures=len(finding["sessions"]))
        excerpt = (guidance.exercise_context or {}).get(finding["exercise"])
        if excerpt:
            item["context"] = excerpt
        menu.append(item)
    packet = json.dumps(dict(context=context, observations=menu,
                             reply="QUIET or SHOW <choice>. Select at most one observation. No actions."))
    # Freeze wire bytes before waiting: even an in-place correction must invalidate the selection.
    frames = {}
    for i, focus in enumerate(choices, 1):
        frame = json.dumps(dict(request=request, focus=focus), separators=(",", ":"), ensure_ascii=False)
        if len(frame.encode()) > 8192:
            return None
        frames[f"SHOW {i}"] = frame
    return packet, frames


def assess(current, ask):
    """Current must return None on generation loss, withdrawal, disable or account change.

    Return a candidate only. The caller must still check applicability at delivery.
    """
    try:
        prepared = _prepare(current())
        if not prepared:
            return None
        packet, frames = prepared
        choice = ask(packet)
        if not isinstance(choice, str) or choice not in frames:
            return None
        if _prepare(current()) != prepared:
            return None
        return frames[choice]
    except (OSError, ValueError):
        return None
