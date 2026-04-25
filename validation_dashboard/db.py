"""
SQLite helper for Validation Dashboard.
Stores every validation run so the dashboard can show history.
"""
import sqlite3
import json
import os

DB_PATH = os.path.join(os.path.dirname(__file__), "validation_results.db")


def init_db():
    conn = sqlite3.connect(DB_PATH)
    conn.execute("""
        CREATE TABLE IF NOT EXISTS validation_runs (
            id          INTEGER PRIMARY KEY AUTOINCREMENT,
            timestamp   TEXT NOT NULL,
            status      TEXT NOT NULL,
            total       INTEGER DEFAULT 0,
            errors      INTEGER DEFAULT 0,
            warnings    INTEGER DEFAULT 0,
            issues_json TEXT,
            source      TEXT DEFAULT 'mcp'
        )
    """)
    conn.commit()
    conn.close()


def insert_run(timestamp, status, total, errors, warnings, issues_json, source="mcp"):
    conn = sqlite3.connect(DB_PATH)
    conn.execute(
        """INSERT INTO validation_runs
           (timestamp, status, total, errors, warnings, issues_json, source)
           VALUES (?, ?, ?, ?, ?, ?, ?)""",
        (timestamp, status, int(total), int(errors), int(warnings),
         json.dumps(issues_json), source)
    )
    conn.commit()
    conn.close()


def get_runs(limit=10):
    conn = sqlite3.connect(DB_PATH)
    rows = conn.execute(
        """SELECT id, timestamp, status, total, errors, warnings, issues_json, source
           FROM validation_runs ORDER BY id DESC LIMIT ?""",
        (limit,)
    ).fetchall()
    conn.close()
    result = []
    for row in rows:
        result.append({
            "id":        row[0],
            "timestamp": row[1],
            "status":    row[2],
            "total":     row[3],
            "errors":    row[4],
            "warnings":  row[5],
            "issues":    json.loads(row[6]) if row[6] else [],
            "source":    row[7],
        })
    return result


def get_latest_run():
    runs = get_runs(1)
    return runs[0] if runs else None
