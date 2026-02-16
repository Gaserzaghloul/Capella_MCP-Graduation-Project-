# 🚀 Capella MCP - Team Setup Guide

This guide explains how to set up the **Capella AI Agent** on a new laptop.

---

## 📋 Prerequisites
Before you start, make sure you have:
1.  **Capella 6.0**: [Download Here](https://www.eclipse.org/capella/download.html)
2.  **Java 17 (JDK)**: Required for the Eclipse plugin.
3.  **Python 3.10+**: Required for the MCP server.
4.  **Claude Desktop App**: [Download Here](https://claude.ai/download)

---

## 🛠️ Step 1: Clone the Repository
Clone this repository to your local machine.
```bash
git clone <YOUR_REPO_URL>
cd <REPO_FOLDER>
```
*Note: Throughout this guide, we assume you are in the `starting_work_to_test_arch` folder.*

---

## 🐍 Step 2: Set Up Python
The "Brain" of the agent runs in Python.

1.  **Navigate to the python folder:**
    ```bash
    cd python-brain
    ```

2.  **Create a virtual environment:**
    ```bash
    python -m venv .venv
    ```

3.  **Activate it:**
    *   **Windows:** `.venv\Scripts\activate`
    *   **Mac/Linux:** `source .venv/bin/activate`

4.  **Install dependencies:**
    ```bash
    pip install -r requirements.txt
    ```

---

## ☕ Step 3: Set Up Eclipse (The "Hands")

1.  **Open Eclipse/Capella**.
2.  **Import the Plugin:**
    *   `File` -> `Import` -> `Existing Projects into Workspace`.
    *   Select the `capella-hands` folder from this repo.
3.  **Run the Gateway:**
    *   Right-click `capella-hands` in Project Explorer.
    *   `Run As` -> `Eclipse Application`.
    *   This launches a **new Capella window**.
    *   **Wait** until you see this in the Console of the *first* Eclipse:
        > `Gateway Server Started on Port 25333`

---

## 🤖 Step 4: Configure Claude Desktop
Claude needs to know where your Python script is.

1.  **Open the Config File:**
    *   On Windows, open File Explorer and type: `%APPDATA%\Claude`
    *   Open (or create) `claude_desktop_config.json`.

2.  **Paste this Configuration:**
    *   ⚠️ **IMPORTANT:** You must change the paths to match YOUR computer!

```json
{
  "mcpServers": {
    "capella": {
      "command": "C:\\Users\\YOUR_USERNAME\\path\\to\\repo\\python-brain\\.venv\\Scripts\\python.exe",
      "args": [
        "C:\\Users\\YOUR_USERNAME\\path\\to\\repo\\python-brain\\mcp_server.py"
      ]
    }
  }
}
```

3.  **Restart Claude Desktop.**
    *   Quit it fully (from the system tray) and open it again.
    *   Look for the 🔌 plug icon.

---

## ✅ Step 5: specific instructions 
1.  **Start the "Hands"**: Run the Eclipse Application (Step 3).
2.  **Start the "Brain"**: Open Claude Desktop (automatically starts Python).
3.  **Chat**:
    > "Create a new project called 'TeamProject'."
