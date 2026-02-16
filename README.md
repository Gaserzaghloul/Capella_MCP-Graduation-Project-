# 🎯 Quick Start Guide

## What is This?

This is a complete working implementation of the "Ghost Hand" architecture:
- **Java Plugin** (`capella-hands`): Runs inside Eclipse, exposes Capella via Py4J
- **Python Brain** (`python-brain`): MCP server that connects Claude Desktop to Capella

---

## 📁 Project Structure

```
starting_work_to_test_arch/
├── SETUP_GUIDE.md          ← READ THIS FIRST (detailed setup)
├── README.md               ← You are here
├── CLAUDE_CONFIG.md        ← Claude Desktop configuration
├── capella-hands/          ← Java plugin source code
│   ├── Activator.java
│   └── CapellaEntryPoint.java
└── python-brain/           ← Python MCP server
    ├── requirements.txt
    ├── test_connection.py  ← Run this first to test
    └── mcp_server.py       ← Main MCP server for Claude
```

---

## 🚀 Step-by-Step Execution Order

### Phase 1: Setup Environment (ONE TIME)
1. Follow `SETUP_GUIDE.md` to:
   - Install Eclipse RCP with Java 17
   - Configure Target Platform (Capella plugins)
   - Create the Java plugin project
   - Setup Python virtual environment

### Phase 2: Copy Source Code
1. **Java files:** Copy from `capella-hands/` folder into your Eclipse project:
   - `Activator.java` → `src/org/capella/mcp/hands/`
   - `CapellaEntryPoint.java` → `src/org/capella/mcp/hands/`

2. **Python files:** Already in `python-brain/` folder, ready to use

### Phase 3: Test the Connection (BEFORE Claude)
1. **Start Java Plugin:**
   - In Eclipse: Right-click project → `Run As` → `Eclipse Application`
   - Wait for console message: `✅ Gateway Server Started on Port 25333`
   - Keep this window open

2. **Test Python Connection:**
   ```powershell
   cd python-brain
   .\.venv\Scripts\Activate.ps1
   python test_connection.py
   ```
   - Expected output: `✅ All tests passed!`

3. **If it works:** Architecture is validated! Proceed to Phase 4
   **If it fails:** Check console for errors, verify port 25333 is free

### Phase 4: Integrate with Claude Desktop
1. Follow `CLAUDE_CONFIG.md` to configure Claude Desktop
2. Restart Claude Desktop
3. In Claude, type: `"ping the Capella system"`
4. Claude should respond with connection confirmation

---

## 🔍 How to Verify Java 17

Before starting, verify Eclipse is using Java 17:

```powershell
# In Eclipse
Help → About Eclipse IDE → Installation Details → Configuration
# Search for: java.version = 17.0.X
```

If not Java 17:
1. Download from: https://adoptium.net/temurin/releases/?version=17
2. In Eclipse Installer, click folder icon next to "Java 17+ VM"
3. Select the downloaded JDK 17

---

## ⚠️ Common Issues

### Issue 1: "Address already in use: 25333"
**Solution:** Another Java process is running. Kill all `javaw.exe` in Task Manager.

### Issue 2: "Cannot resolve org.polarsys.capella"
**Solution:** Target Platform not set correctly. Re-follow `SETUP_GUIDE.md` Part B.

### Issue 3: "py4j.protocol.Py4JNetworkError"
**Solution:** Java plugin not running. Make sure Eclipse Application is launched.

---

## ⚠️ Common Pitfalls & Troubleshooting (Team Guide)

> [!CAUTION]
> **The MANIFEST.MF file is the #1 source of errors.**

| Issue | Symptom | Fix |
| :--- | :--- | :--- |
| **Blank Line Missing** | Plugin fails to load quietly | Ensure `MANIFEST.MF` ends with a completely blank line. |
| **Singleton Missing** | `Plug-ins declaring extensions...` error | Add `;singleton:=true` to `Bundle-SymbolicName` line. |
| **JAR Filename Mismatch** | `ClassNotFoundException: py4j...` | Ensure filename match in `lib/`, Build Path, and Manifest. |
| **Wrong Console** | No "Ghost Hand" logo shown | You must check the Console view in **Window 2 (Runtime Workbench)**. |
| **Py4J Version** | Python can't connect | Use `py4j==0.10.9.7` on both Java and Python sides. |

---

## 📚 Next Steps After Validation

Once basic connection works:
1. Implement real Capella API calls in `CapellaEntryPoint.java`
2. Add more MCP tools in `mcp_server.py`
3. Test complex prompts with Claude Desktop

---

## 🆘 Need Help?

1. Check console output in both Eclipse and Python
2. Verify each phase completes before moving to next
3. Review `SETUP_GUIDE.md` for detailed troubleshooting
