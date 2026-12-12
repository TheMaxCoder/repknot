"""Synthetic replay of background work. The host supplies dates and epoch seconds."""
from dataclasses import dataclass
from datetime import date


@dataclass(frozen=True)
class Job:
    kind: str
    source: str
    revision: int
    period: str
    attempt: int


class Events:
    def __init__(self, memory):
        self.db = memory.db
        self.db.executescript("""
            CREATE TABLE IF NOT EXISTS jobs (
                kind TEXT, source TEXT, revision INTEGER, period TEXT, due INTEGER,
                attempt INTEGER DEFAULT 0, lease INTEGER, result TEXT,
                PRIMARY KEY(kind,source,period)
            );
            CREATE TABLE IF NOT EXISTS weekly_alerts (period TEXT PRIMARY KEY);
            CREATE TRIGGER IF NOT EXISTS invalidate_jobs AFTER UPDATE OF value ON records
            WHEN NEW.value IS NULL BEGIN
                DELETE FROM jobs WHERE source=OLD.id;
            END;
        """)

    def workout(self, source, revision, *, due):
        self._schedule("workout", source, revision, "", due)

    def followup(self, source, revision, *, due):
        self._schedule("followup", source, revision, "", due)

    def weekly(self, source, revision, training_day: date, *, due):
        year, week, _ = training_day.isocalendar()
        self._schedule("weekly", source, revision, f"{year}-W{week:02}", due)

    def _schedule(self, kind, source, revision, period, due):
        # Replayed inputs cannot postpone existing jobs or reset an active lease.
        self.db.execute("""
            INSERT OR IGNORE INTO jobs(kind,source,revision,period,due)
            SELECT ?,id,revision,?,? FROM records
            WHERE id=? AND revision=? AND value IS NOT NULL AND kind=?
        """, (kind, period, due, source, revision, "followup" if kind == "followup" else "fact"))

    def claim(self, *, now):
        row = self.db.execute("""
            UPDATE jobs SET lease=?,attempt=attempt+1 WHERE rowid=(
                SELECT rowid FROM jobs WHERE due<=? AND result IS NULL
                    AND (lease IS NULL OR lease<=?)
                ORDER BY due,kind,source,period LIMIT 1
            ) RETURNING kind,source,revision,period,attempt
        """, (now + 120, now, now)).fetchone()
        return Job(*row) if row else None

    def finish(self, job, result, *, now):
        if not isinstance(result, str) or not result.strip():
            raise ValueError("Missing assessment")
        self.db.execute("BEGIN IMMEDIATE")
        try:
            updated = self.db.execute("""
                UPDATE jobs SET result=?,lease=NULL
                WHERE kind=? AND source=? AND revision=? AND period=? AND attempt=?
                    AND result IS NULL AND lease>?
            """, (result, job.kind, job.source, job.revision, job.period, job.attempt, now)).rowcount
            if updated and job.kind == "weekly":
                # A durable deduplication key only. No personal content or notification transport.
                self.db.execute("INSERT OR IGNORE INTO weekly_alerts VALUES (?)", (job.period,))
            self.db.execute("COMMIT")
            return updated == 1
        except BaseException:
            self.db.execute("ROLLBACK")
            raise

    def results(self):
        return [r[0] for r in self.db.execute(
            "SELECT result FROM jobs WHERE result IS NOT NULL ORDER BY due,kind,source,period")]

    def alerts(self):
        return [r[0] for r in self.db.execute("SELECT period FROM weekly_alerts ORDER BY period")]
