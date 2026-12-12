"""Offline v1 replay. Input is one trusted owner's complete uploaded snapshot, not a model response."""
from collections import Counter, defaultdict
from dataclasses import dataclass
from datetime import date
import hashlib
import json
import math


@dataclass(frozen=True)
class Attempt:
    session: str
    day: date
    number: int | None
    position: int
    unit: str
    timed: bool
    load: float | None
    top: tuple  # (reps or elapsed seconds, optional reps in reserve), in set order

    def comparable(self, other):
        return (self.position == other.position and self.unit == other.unit and
                self.timed == other.timed and self.load == other.load and len(self.top) == len(other.top))

    def compare(self, other):
        effort = not self.timed and all(rir is not None for _, rir in self.top + other.top)

        def total(sets):
            # Match Kotlin's left-to-right Double addition, including fractional reps.
            result = 0.0
            for value, rir in sets:
                result += value + (rir if effort else 0)
            return result

        base = total(other.top)
        delta = total(self.top) - base
        step = 5 if self.timed else 1
        if delta >= step:
            return "UP"
        if delta <= -max(step * len(self.top), 0.05 * base):
            return "DOWN"
        return "HOLD"


def _ordered(rows):
    return sorted(rows, key=lambda row: row.get("position", 0))


def _number(value):
    return type(value) in (float, int) and math.isfinite(value)


def _attempt(session, day, position, exercise):
    sets = _ordered(exercise["sets"])
    if not sets or len(sets) < (exercise.get("planned_sets") or 0):
        return None
    unit = sets[0]["unit"]
    timed = sets[0].get("reps") is None
    values = []
    for row in sets:
        load = row.get("load")
        if row["unit"] != unit or (row.get("reps") is None) != timed:
            return None
        if not (load is None and unit == "bodyweight") and not _number(load):
            return None
        value = row.get("duration_s" if timed else "reps")
        if not _number(value) or value <= 0 or (timed and type(value) is not int):
            return None
        rir = row.get("rir")
        if rir is not None and type(rir) is not int:
            return None
        values.append((None if load is None else float(load), float(value), rir))
    highest = max((load for load, _, _ in values if load is not None), default=None)
    top = tuple((value, rir) for load, value, rir in values if load == highest)
    number = session["number"]
    return Attempt(session["id"], day, number if 0 < number < 2**31 else None,
                   position, unit.upper(), timed, highest, top)


def _focus(exercise, history, workout):
    history.sort(key=lambda a: (a.day, a.number is None, a.number, a.session))
    latest = history[-1]
    if latest.session != workout:
        return None
    for a, b in zip(history, history[1:]):
        if a.day == b.day and (b.number is None or a.number == b.number):
            return None
    evidence = [latest]
    for past in reversed(history[:-1]):
        if not latest.comparable(past):
            continue
        if (evidence[-1].day - past.day).days >= 14:
            break
        evidence.append(past)
    signal = latest.compare(evidence[1]) if len(evidence) > 1 else "INSUFFICIENT"
    if (signal == "HOLD" and len(evidence) >= 4 and (latest.day - evidence[-1].day).days >= 21
            and all(latest.compare(a) == "HOLD" for a in evidence[1:])):
        signal = "FLAT_RUN"
    return dict(exercise=exercise, unit=latest.unit, signal=signal,
                sessions=[a.session for a in reversed(evidence)])


def _window(sessions, through):
    window = {}
    for row in sessions:
        day = date.fromisoformat(row["performed_on"])
        if day.isoformat() != row["performed_on"]:
            raise ValueError("noncanonical training date")
        if not 0 <= (through - day).days < 28:
            continue
        key, revision = row["id"], row["revision"]
        if not isinstance(key, str) or not key.strip() or key in window:
            raise ValueError("invalid or duplicate session")
        if type(revision) is not int or not 0 < revision < 2**63:
            raise ValueError("invalid server revision")
        window[key] = (day, row)
    versions = [[key, str(row["revision"])] for key, (_, row) in sorted(window.items())]
    material = f"weekly-v1\n{through}\n" + json.dumps(versions, separators=(",", ":"), ensure_ascii=False)
    return hashlib.sha256(material.encode()).hexdigest(), window


def focuses(sessions, *, owner, through, request, now):
    """Return only v1 choices. Caller supplies trusted scope, training day and current time independently."""
    try:
        if (any(type(n) is not int or not 0 <= n < 2**63 for n in
                (request["version"], request["issued"], request["expires"], now))
                or request["version"] != 1 or not owner.strip() or owner != request["account"]
                or not request["requestId"].strip() or not request["issued"] <= now < request["expires"]
                or request["expires"] - request["issued"] > 7 * 86400):
            return []
        digest, window = _window(sessions, through)
        workout = request["workout"]
        if digest != request["revision"] or workout not in window or (through - window[workout][0]).days >= 7:
            return []
        attempts = defaultdict(list)
        for day, row in window.values():
            if type(row["light"]) is not bool or type(row["number"]) is not int:
                return []
            if row["light"]:
                continue
            exercises = _ordered(row["exercises"])
            if any(s.get("unit") not in ("kg", "lb", "plates", "bodyweight")
                   for e in exercises for s in e["sets"]):
                continue  # Android excludes the entire session, not just the malformed set.
            counts = Counter(e["exercise_id"] for e in exercises)
            for position, exercise in enumerate(exercises):
                key = exercise["exercise_id"]
                if key.strip() and counts[key] == 1:
                    attempt = _attempt(row, day, position, exercise)
                    if attempt:
                        attempts[key].append(attempt)
        return [focus for key, history in sorted(attempts.items()) if (focus := _focus(key, history, workout))]
    except (KeyError, TypeError, ValueError, AttributeError, OverflowError):
        return []  # Incomplete snapshot or request. Never emit a partial result on a decoding error.
