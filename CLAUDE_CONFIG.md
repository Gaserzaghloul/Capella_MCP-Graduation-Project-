# 🤖 Claude Desktop Configuration Guide

## What This Does

Connects Claude Desktop to your Capella MCP server, allowing you to control Capella using natural language.

---

## Step 1: Locate Config File

The configuration file location:
```
%APPDATA%\Claude\claude_desktop_config.json
```

Full path example:
```
C:\Users\ELMADENA\AppData\Roaming\Claude\claude_desktop_config.json
```

### How to Open:
1. Press `Windows + R`
2. Type: `%APPDATA%\Claude`
3. Press Enter
4. Open `claude_desktop_config.json` in Notepad or VS Code

---

## Step 2: Add MCP Server Configuration

**If file is empty or doesn't have `mcpServers`:**
```json
{
  "mcpServers": {
    "capella-mcp": {
      "command": "python",
      "args": [
        "C:\\Users\\ELMADENA\\Desktop\\Graduation_repo\\MCP\\AE\\starting_work_to_test_arch\\python-brain\\mcp_server.py"
      ],
      "env": {
        "PYTHONPATH": "C:\\Users\\ELMADENA\\Desktop\\Graduation_repo\\MCP\\AE\\starting_work_to_test_arch\\python-brain\\.venv\\Lib\\site-packages"
      }
    }
  }
}
```

**If file already has other MCP servers:**
```json
{
  "mcpServers": {
    "existing-server": {
      ...existing config...
    },
    "capella-mcp": {
      "command": "python",
      "args": [
        "C:\\Users\\ELMADENA\\Desktop\\Graduation_repo\\MCP\\AE\\starting_work_to_test_arch\\python-brain\\mcp_server.py"
      ],
      "env": {
        "PYTHONPATH": "C:\\Users\\ELMADENA\\Desktop\\Graduation_repo\\MCP\\AE\\starting_work_to_test_arch\\python-brain\\.venv\\Lib\\site-packages"
      }
    }
  }
}
```

⚠️ **IMPORTANT:** Use double backslashes (`\\`) in Windows paths!

---

## Step 3: Use Virtual Environment Python (Recommended)

Instead of system Python, use the venv Python directly:

```json
{
  "mcpServers": {
    "capella-mcp": {
      "command": "C:\\Users\\ELMADENA\\Desktop\\Graduation_repo\\MCP\\AE\\starting_work_to_test_arch\\python-brain\\.venv\\Scripts\\python.exe",
      "args": [
        "C:\\Users\\ELMADENA\\Desktop\\Graduation_repo\\MCP\\AE\\starting_work_to_test_arch\\python-brain\\mcp_server.py"
      ]
    }
  }
}
```

This ensures all dependencies (py4j, mcp) are available.

---

## Step 4: Verify Configuration

Before restarting Claude:

1. **Check Python path exists:**
   ```powershell
   Test-Path "C:\Users\ELMADENA\Desktop\Graduation_repo\MCP\AE\starting_work_to_test_arch\python-brain\.venv\Scripts\python.exe"
   ```
   Should return: `True`

2. **Check script exists:**
   ```powershell
   Test-Path "C:\Users\ELMADENA\Desktop\Graduation_repo\MCP\AE\starting_work_to_test_arch\python-brain\mcp_server.py"
   ```
   Should return: `True`

3. **Verify JSON syntax:**
   - Copy your config
   - Paste into: https://jsonlint.com/
   - Should say "Valid JSON"

---

## Step 5: Restart Claude Desktop

1. **Close Claude Desktop completely:**
   - Right-click Claude icon in system tray → Exit
   - OR open Task Manager → End `claude.exe`

2. **Restart Claude Desktop**

3. **Check connection:**
   - Look for 🔌 icon in bottom-left corner
   - It should list "capella-mcp" as available

---

## Step 6: Test with Prompts

### Test 1: Basic Connection
```
Ping the Capella system
```
**Expected:** Claude uses `ping` tool and shows "Pong from Capella Hands!"

### Test 2: Create Component
```
Create a logical component named "Engine_ECU"
```
**Expected:** Claude uses `create_logical_component` tool and confirms creation

### Test 3: Get Info
```
Show me the current Capella model information
```
**Expected:** Claude uses `get_model_info` tool and displays model data

---

## 🔍 Debugging Claude Connection

### Check Claude Logs
Claude writes logs to:
```
%APPDATA%\Claude\logs\
```

Look for errors mentioning `capella-mcp` or Python.

### Common Errors

**Error: "MCP server capella-mcp failed to start"**
- **Cause:** Python path wrong or script missing
- **Fix:** Verify paths in Step 4

**Error: "Tool call failed"**
- **Cause:** Java plugin not running
- **Fix:** Start Eclipse Application (Run As → Eclipse Application)

**Error: "Connection refused"**
- **Cause:** Gateway server not started on port 25333
- **Fix:** Check Eclipse console for "Gateway Server Started"

---

## 📊 Expected Workflow

```
User types in Claude
      ↓
Claude identifies tool to use
      ↓
Claude calls Python script (mcp_server.py)
      ↓
Python connects to Java via Py4J (port 25333)
      ↓
Java executes Capella operation
      ↓
Result flows back to Claude
      ↓
Claude shows result to user
```

---

## ✅ Success Indicators

- 🟢 Claude shows tool usage in conversation (e.g., "Using create_logical_component")
- 🟢 Eclipse console shows `[JAVA]` messages when Claude calls tools
- 🟢 Python logs show `[MCP SERVER]` connection messages
- 🟢 Claude provides specific feedback (not generic responses)

---

## 🎓 Advanced: Multiple Environments

If you have dev and prod environments:

```json
{
  "mcpServers": {
    "capella-dev": {
      "command": "C:\\...\\dev\\python-brain\\.venv\\Scripts\\python.exe",
      "args": ["C:\\...\\dev\\python-brain\\mcp_server.py"]
    },
    "capella-prod": {
      "command": "C:\\...\\prod\\python-brain\\.venv\\Scripts\\python.exe",
      "args": ["C:\\...\\prod\\python-brain\\mcp_server.py"]
    }
  }
}
```

Claude will ask which server to use when you mention "Capella".
