# Starting Work - Capella MCP Integration

This folder contains the **complete, working implementation** of the Ghost Hand architecture for Capella.

## 📚 Documentation Files (Read in Order)

1. **README.md** - Start here for quick overview and execution order
2. **SETUP_GUIDE.md** - Detailed environment setup (Eclipse, Python, Target Platform)
3. **CLAUDE_CONFIG.md** - Claude Desktop integration instructions

## 💻 Source Code

### Java Plugin (capella-hands/)
- `Activator.java` - Plugin lifecycle manager, starts Py4J Gateway
- `CapellaEntryPoint.java` - Methods exposed to Python

### Python Brain (python-brain/)
- `requirements.txt` - Dependencies (py4j, mcp)
- `test_connection.py` - Standalone test script (run BEFORE Claude)
- `mcp_server.py` - MCP server for Claude Desktop integration

## 🎯 Key Paths (Update These!)

These paths are hardcoded in the examples. Update them to match your setup:

- **Capella Plugins:** `C:\Users\ELMADENA\Desktop\Graduation_2_Capella_Setup\capella\plugins`
- **Capella Source:** `C:\Users\ELMADENA\Desktop\Graduation_2_Capella_Setup\capella-6.0.0`
- **Eclipse RCP:** `C:\Eclipse-RCP-2021-06`
- **This Project:** `C:\Users\ELMADENA\Desktop\Graduation_repo\MCP\AE\starting_work_to_test_arch`

## ✅ Validation Checklist

Before asking for help, verify:
- [ ] Java 17 installed (`java -version`)
- [ ] Eclipse RCP using Java 17 (Help → About → Configuration)
- [ ] Target Platform includes Capella plugins
- [ ] Py4J JAR in `capella-hands/lib/`
- [ ] Python venv created and activated
- [ ] `test_connection.py` passes all tests
- [ ] Eclipse console shows "Gateway Server Started on Port 25333"
- [ ] Claude Desktop config file updated with correct paths

## 🚀 Quick Start (For Impatient Developers)

```powershell
# 1. Setup Python (ONE TIME)
cd python-brain
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt

# 2. Start Java Plugin (in Eclipse)
# Right-click project → Run As → Eclipse Application

# 3. Test Connection
python test_connection.py

# 4. If test passes, configure Claude Desktop
# See CLAUDE_CONFIG.md

# 5. Profit! 🎉
```

## 🎓 Architecture Overview

```
┌─────────────────┐
│ Claude Desktop  │
│   (User Input)  │
└────────┬────────┘
         │
    MCP Protocol
         │
┌────────▼────────────┐
│  Python Brain       │
│  (mcp_server.py)    │
└────────┬────────────┘
         │
      Py4J (Port 25333)
         │
┌────────▼────────────┐
│   Java Hands        │
│ (Eclipse Plugin)    │
└────────┬────────────┘
         │
    Capella API
         │
┌────────▼────────────┐
│   Capella Model     │
│  (EMF/Sirius)       │
└─────────────────────┘
```

## 📞 Support

If something doesn't work:
1. Check console output (both Eclipse and Python)
2. Verify paths in config files match your system
3. Review SETUP_GUIDE.md troubleshooting section
4. Check Claude Desktop logs in `%APPDATA%\Claude\logs\`
