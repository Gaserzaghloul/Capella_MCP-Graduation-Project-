import sqlite3
import time
import os
import psutil
from datetime import datetime

DB_PATH = os.path.join(os.path.dirname(__file__), "performance_metrics.db")

class PerformanceTracker:
    def __init__(self):
        self._init_db()
        self.current_session_id = None
        self.last_tool_end_time = None

    def _init_db(self):
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        
        # Table for Sessions
        cursor.execute('''
            CREATE TABLE IF NOT EXISTS sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                start_time DATETIME DEFAULT CURRENT_TIMESTAMP,
                label TEXT
            )
        ''')
        
        # Table for tool execution metrics (Updated Schema)
        cursor.execute('''
            CREATE TABLE IF NOT EXISTS tool_metrics (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp DATETIME DEFAULT CURRENT_TIMESTAMP,
                session_id INTEGER,
                tool_name TEXT,
                total_latency_ms REAL,
                bridge_overhead_ms REAL,
                llm_turnaround_ms REAL, -- Parameter 4
                lock_unlock_ms REAL,    -- Parameter 2 (Java)
                refresh_ms REAL,        -- Parameter 3 (Java)
                logic_ms REAL,          -- Internal Logic (Java)
                status TEXT,   
                details TEXT,
                FOREIGN KEY (session_id) REFERENCES sessions(id)
            )
        ''')
        
        cursor.execute('''
            CREATE TABLE IF NOT EXISTS system_metrics (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp DATETIME DEFAULT CURRENT_TIMESTAMP,
                session_id INTEGER,
                cpu_percent REAL,
                ram_percent REAL,
                mem_available_mb REAL,
                FOREIGN KEY (session_id) REFERENCES sessions(id)
            )
        ''')
        
        conn.commit()
        conn.close()

    def start_new_session(self, label=None):
        """Force-start a brand new session, abandoning the old one.
        Called once when the MCP server boots up."""
        if not label:
            label = f"Session {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}"
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        cursor.execute('INSERT INTO sessions (label) VALUES (?)', (label,))
        self.current_session_id = cursor.lastrowid
        self.last_tool_end_time = None
        conn.commit()
        conn.close()
        print(f"[TRACKER] 🆕 New session created: id={self.current_session_id}, label='{label}'")
        return self.current_session_id

    def ensure_session(self, label=None):
        """Checks if a newer session exists in the DB (created by Dashboard) 
        and joins it, otherwise stays on current or creates first session."""
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        
        # 1. Check for the absolute latest session in the DB
        cursor.execute('SELECT id FROM sessions ORDER BY id DESC LIMIT 1')
        row = cursor.fetchone()
        
        if row:
            latest_id = row[0]
            # If the DB has a NEWER session than our current one, switch to it!
            if self.current_session_id is None or latest_id > self.current_session_id:
                import sys
                print(f"[TRACKER] 🔄 Auto-switching to newer session ID={latest_id}", file=sys.stderr)
                self.current_session_id = latest_id
                self.last_tool_end_time = None # Reset turnaround for new session
                conn.close()
                return latest_id
            
            # If we already have a session and no newer exists, verify it still exists
            cursor.execute('SELECT count(*) FROM sessions WHERE id = ?', (self.current_session_id,))
            if cursor.fetchone()[0] > 0:
                conn.close()
                return self.current_session_id
                
        # 2. If NO sessions exist at all, create one
        if not label:
            label = f"Session {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}"
            
        cursor.execute('INSERT INTO sessions (label) VALUES (?)', (label,))
        self.current_session_id = cursor.lastrowid
        conn.commit()
        conn.close()
        
        import sys
        print(f"[TRACKER] 🆕 New session created: id={self.current_session_id}", file=sys.stderr)
        return self.current_session_id

    def log_tool_execution(self, tool_name, total_latency_ms, java_metrics, status="SUCCESS", details=""):
        """
        Logs tool execution with 4 exactly requested parameters:
        1. Bridge Overhead
        2. Lock & Unlock (from Java)
        3. Sirius Lag (from Java)
        4. LLM Turnaround (Python)
        """
        sid = self.ensure_session()
        
        # 1. Bridge Overhead = Total - Java Total
        java_total = java_metrics.get("duration_ms", 0)
        bridge_overhead = max(0, total_latency_ms - java_total)
        
        # 2 & 3. Lock and Refresh (from Java response)
        lock_ms = java_metrics.get("lock_ms", 0)
        refresh_ms = java_metrics.get("refresh_ms", 0)
        logic_ms = java_metrics.get("logic_ms", 0)
        
        # 4. LLM Turnaround (since last tool end)
        llm_turnaround = 0
        now = time.time()
        if self.last_tool_end_time is not None:
            llm_turnaround = (now - self.last_tool_end_time - (total_latency_ms/1000.0)) * 1000
            llm_turnaround = max(0, llm_turnaround)
        
        self.last_tool_end_time = now

        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        cursor.execute('''
            INSERT INTO tool_metrics (
                session_id, tool_name, total_latency_ms, bridge_overhead_ms, 
                llm_turnaround_ms, lock_unlock_ms, refresh_ms, logic_ms, 
                status, details, timestamp
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, datetime('now', 'localtime'))
        ''', (sid, tool_name, total_latency_ms, bridge_overhead, llm_turnaround, lock_ms, refresh_ms, logic_ms, status, str(details)))
        conn.commit()
        conn.close()
        self.log_system_health()

    def log_system_health(self):
        sid = self.current_session_id
        cpu = psutil.cpu_percent()
        ram = psutil.virtual_memory()
        
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        cursor.execute('''
            INSERT INTO system_metrics (session_id, cpu_percent, ram_percent, mem_available_mb, timestamp)
            VALUES (?, ?, ?, ?, datetime('now', 'localtime'))
        ''', (sid, cpu, ram.percent, ram.available / (1024 * 1024)))
        conn.commit()
        conn.close()

    def get_sessions(self):
        conn = sqlite3.connect(DB_PATH)
        conn.row_factory = sqlite3.Row
        cursor = conn.cursor()
        cursor.execute('SELECT * FROM sessions ORDER BY start_time DESC')
        rows = [dict(row) for row in cursor.fetchall()]
        conn.close()
        return rows

    def delete_session(self, sid):
        conn = sqlite3.connect(DB_PATH)
        cursor = conn.cursor()
        cursor.execute('DELETE FROM tool_metrics WHERE session_id = ?', (sid,))
        cursor.execute('DELETE FROM system_metrics WHERE session_id = ?', (sid,))
        cursor.execute('DELETE FROM sessions WHERE id = ?', (sid,))
        conn.commit()
        conn.close()

    def get_session_metrics(self, sid):
        conn = sqlite3.connect(DB_PATH)
        conn.row_factory = sqlite3.Row
        cursor = conn.cursor()
        cursor.execute('SELECT * FROM tool_metrics WHERE session_id = ? ORDER BY timestamp ASC', (sid,))
        tool_rows = [dict(row) for row in cursor.fetchall()]
        cursor.execute('SELECT * FROM system_metrics WHERE session_id = ? ORDER BY timestamp ASC', (sid,))
        sys_rows = [dict(row) for row in cursor.fetchall()]
        conn.close()
        return {"tool_metrics": tool_rows, "system_metrics": sys_rows}

tracker = PerformanceTracker()
