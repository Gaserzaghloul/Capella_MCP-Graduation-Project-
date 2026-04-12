import sqlite3
import os

# Update DB_PATH to be dynamic relative to this script
DB_PATH = os.path.join(os.path.dirname(__file__), "performance_metrics.db")

def migrate():
    if not os.path.exists(DB_PATH):
        print(f"No database found at {DB_PATH}. Skipping migration.")
        return

    conn = sqlite3.connect(DB_PATH)
    cursor = conn.cursor()

    # 1. Create sessions table if missing
    cursor.execute('''
        CREATE TABLE IF NOT EXISTS sessions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            start_time DATETIME DEFAULT CURRENT_TIMESTAMP,
            label TEXT
        )
    ''')

    # 2. Add columns to tool_metrics if missing
    columns = [
        ('session_id', 'INTEGER'),
        ('llm_turnaround_ms', 'REAL'),
        ('lock_unlock_ms', 'REAL'),
        ('refresh_ms', 'REAL'),
        ('logic_ms', 'REAL')
    ]
    
    for col_name, col_type in columns:
        try:
            cursor.execute(f"ALTER TABLE tool_metrics ADD COLUMN {col_name} {col_type}")
            print(f"Added column {col_name} to tool_metrics.")
        except sqlite3.OperationalError:
            print(f"Column {col_name} already exists in tool_metrics.")

    # 3. Add column to system_metrics if missing
    try:
        cursor.execute("ALTER TABLE system_metrics ADD COLUMN session_id INTEGER")
        print("Added column session_id to system_metrics.")
    except sqlite3.OperationalError:
        print("Column session_id already exists in system_metrics.")

    conn.commit()
    conn.close()
    print("Migration complete.")

if __name__ == "__main__":
    migrate()
