from flask import Flask, render_template, jsonify, request
import sqlite3
import os
import sys

from performance_tracker import DB_PATH

app = Flask(__name__)

def get_db_connection():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn

@app.route("/")
def index():
    return render_template("index.html")

@app.route("/api/sessions", methods=["POST"])
def create_session():
    from datetime import datetime
    conn = get_db_connection()
    label = f"Session {datetime.now().strftime('%H:%M:%S')}"
    cursor = conn.execute('INSERT INTO sessions (label) VALUES (?)', (label,))
    new_id = cursor.lastrowid
    conn.commit()
    conn.close()
    return jsonify({"id": new_id, "label": label, "start_time": datetime.now().isoformat()})

@app.route("/api/sessions")
def list_sessions():
    conn = get_db_connection()
    sessions = conn.execute('SELECT * FROM sessions ORDER BY start_time DESC').fetchall()
    conn.close()
    return jsonify([dict(row) for row in sessions])

@app.route("/api/session/<int:sid>")
def get_session(sid):
    conn = get_db_connection()
    tool_metrics = conn.execute('SELECT * FROM tool_metrics WHERE session_id = ? ORDER BY timestamp ASC', (sid,)).fetchall()
    system_metrics = conn.execute('SELECT * FROM system_metrics WHERE session_id = ? ORDER BY timestamp ASC', (sid,)).fetchall()
    conn.close()
    
    return jsonify({
        "tool_metrics": [dict(row) for row in tool_metrics],
        "system_metrics": [dict(row) for row in system_metrics]
    })

@app.route("/api/session/<int:sid>", methods=["DELETE"])
def delete_session(sid):
    conn = get_db_connection()
    conn.execute('DELETE FROM tool_metrics WHERE session_id = ?', (sid,))
    conn.execute('DELETE FROM system_metrics WHERE session_id = ?', (sid,))
    conn.execute('DELETE FROM sessions WHERE id = ?', (sid,))
    conn.commit()
    conn.close()
    return jsonify({"status": "success"})

@app.route("/api/session/<int:sid>/rename", methods=["POST"])
def rename_session(sid):
    data = request.json
    label = data.get("label")
    conn = get_db_connection()
    conn.execute('UPDATE sessions SET label = ? WHERE id = ?', (label, sid))
    conn.commit()
    conn.close()
    return jsonify({"status": "success"})

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5050, debug=True)
