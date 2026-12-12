"""Synthetic workspace. Only trusted host code writes records and declares provenance."""
import json
import sqlite3


class Stale(ValueError):
    pass


ORIGINS = {
    "fact": {"record"},
    "preference": {"owner"},
    "report": {"owner"},
    "message": {"owner", "coach"},
    "hypothesis": {"coach"},
    "decision": {"owner", "coach"},
    "followup": {"coach"},
    "summary": {"coach"},
}


class Memory:
    def __init__(self, path):
        self.db = sqlite3.connect(path, autocommit=True)
        self.db.execute("PRAGMA secure_delete = ON")
        self.db.executescript("""
            CREATE TABLE IF NOT EXISTS records (
                id TEXT PRIMARY KEY, kind TEXT NOT NULL, origin TEXT NOT NULL,
                revision INTEGER NOT NULL, value TEXT
            );
            CREATE TABLE IF NOT EXISTS dependencies (
                child TEXT, parent TEXT, revision INTEGER NOT NULL, PRIMARY KEY(child, parent)
            );
        """)

    def close(self):
        self.db.close()

    def record(self, key, kind, origin, value, *, expected=0, sources=None):
        if not key or not isinstance(value, str) or not value.strip() or origin not in ORIGINS.get(kind, ()):
            raise ValueError("Invalid record")
        if origin == "coach" and not sources:
            raise ValueError("Derived records need evidence")
        self._change(key, expected, (kind, origin, value), sources or {})

    def forget(self, key, *, expected):
        self._change(key, expected, None, {})

    def _change(self, key, expected, record, sources):
        db = self.db
        db.execute("BEGIN IMMEDIATE")
        try:
            old = db.execute("SELECT revision,kind,origin,value FROM records WHERE id=?", (key,)).fetchone()
            if (old[0] if old else 0) != expected or (record is None and (not old or old[3] is None)):
                raise Stale("Revision changed")
            if old and record and old[1:3] != record[:2]:
                raise ValueError("Cannot change authority or record type")
            # Tombstones retain the revision, never the forgotten content.
            affected = {row[0] for row in db.execute("""
                WITH RECURSIVE affected(id) AS (
                    SELECT ? UNION SELECT child FROM dependencies JOIN affected ON parent=id
                ) SELECT id FROM affected
            """, (key,))}
            for parent, revision in sources.items():
                if parent in affected:
                    raise ValueError("Circular provenance")
                if not db.execute("SELECT 1 FROM records WHERE id=? AND revision=? AND value IS NOT NULL",
                                  (parent, revision)).fetchone():
                    raise Stale("Source no longer current")
            for item in affected:
                db.execute("UPDATE records SET value=NULL,revision=revision+1 WHERE id=?", (item,))
                db.execute("DELETE FROM dependencies WHERE child=?", (item,))
            if record:
                db.execute("INSERT OR REPLACE INTO records(id,revision,kind,origin,value) VALUES (?,?,?,?,?)",
                           (key, expected + 1, *record))
                db.executemany("INSERT INTO dependencies VALUES (?,?,?)",
                               [(key, parent, version) for parent, version in sources.items()])
            db.execute("COMMIT")
        except BaseException:
            db.execute("ROLLBACK")
            raise

    def context(self):
        rows = self.db.execute("""
            SELECT id,kind,origin,r.revision,value,parent,d.revision
            FROM records r LEFT JOIN dependencies d ON child=id
            WHERE value IS NOT NULL ORDER BY id,parent
        """)
        items = {}
        for key, kind, origin, revision, value, source, version in rows:
            item = items.setdefault(key, dict(kind=kind, origin=origin, revision=revision,
                                              value=value, sources={}))
            if source is not None:
                item["sources"][source] = version
        return json.dumps(items, sort_keys=True)
