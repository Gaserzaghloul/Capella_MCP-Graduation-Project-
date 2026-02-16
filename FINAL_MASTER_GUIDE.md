# 🎓 Graduation Project: Capella-MCP Master Control Guide

This is the comprehensive technical archive and setup manual for the **Capella Hands** bridge. It documents the entire journey from architectural design to a fully operational natural-language-controlled model environment.

---

## 🏗️ 1. The "Ghost Hand" Architecture

Our solution uses a hybrid architecture to bypass traditional Capella automation limitations:

1.  **Java Hands (`capella-hands`):** An Eclipse Plug-in that lives inside Capella. It has direct API access to the semantic model.
2.  **Py4J Gateway:** A bridge that allows Python to call Java methods in real-time.
3.  **Python Brain (`python-brain`):** A logic layer that translates user prompts into Java method calls via the bridge.

---

## 🕒 2. Project Evolution & Breakthroughs

During the development of this bridge, we solved several "impossible" problems:

### 🚀 Breakthrough 1: Automatic Startup
**Problem:** The bridge had to be started manually every time Capella opened.
**Solution:** Implemented the `org.eclipse.ui.startup` extension and the `IStartup` interface in `Activator.java`. Now, the server starts silently in the background as soon as Capella launches.

### 🧩 Breakthrough 2: OSGi Dependency Resolution
**Problem:** Endless "Bundle cannot be resolved" errors in the `MANIFEST.MF`.
**Solution:** Standardized on **Monolithic Bundles** (specifically `org.polarsys.capella.core.data.gen`). This provides all metadata layers (Operational, System, Logical, Physical) in one stable package.

### 🔍 Breakthrough 3: Robust Model Traversal
**Problem:** Code crashed with `ClassCastException` because it found `Metadata` instead of `Project`.
**Solution:** Replaced simple indexing with a **Deep Semantic Search**. The code now iterates through all resources in the session to find the true `Project` object, making it immune to metadata interference.

### 💾 Breakthrough 4: Live UI Synchronization
**Problem:** Python would create elements, but they wouldn't appear in the Capella UI.
**Solution:** Implemented explicit **Transaction Management** and called `session.save()` at the end of every operation. This forces the Capella UI to refresh and show changes live.

---

## 🛠️ 3. Environment Setup & "Golden Rules"

### 💻 Development Workbench (Host Eclipse)
- **Manifest:** Always include `;singleton:=true` in the Symbolic Name.
- **Sync:** If code redlines appear, perform **Refresh (F5)** -> **Plug-in Tools -> Update Classpath** -> **Clean Project**.

### 🚀 Runtime Workbench (Target Capella)
- **Active Session:** You **MUST** double-click the `.aird` file and see the "Representations" folder. The bridge only works on active sessions.
- **Perspective:** Switch to the **Capella Perspective** (Top-right corner) to see the model tree.

---

## 🖼️ 4. Visualizing Changes in Diagrams

Programmatic changes appear in the **Model Explorer**. To see them in a diagram:
1.  Open any diagram (e.g., `[LAB]`).
2.  Find the new component in the tree.
3.  **Drag and Drop** it onto the diagram canvas.
4.  Alternatively, use the **Refresh** button in the diagram toolbar.

---

## 📋 5. Master Troubleshooting Reference

| Error | Solution |
| :--- | :--- |
| **"No Sirius sessions found"** | Double-click the `.aird` file in the second window. |
| **"ClassCastException"** | Ensure you are using the `for(EObject content : resource.getContents())` loop. |
| **"Port 25333 already in use"** | You have two Runtime Workbenches open. Close all and restart one. |
| **"Bundle not found"** | Check `MANIFEST.MF` for trailing spaces or missing monolithic dependencies. |

---

## 🚀 6. Connecting Claude Desktop
1. Locate your `claude_desktop_config.json`.
2. Add the path to your `python-brain/mcp_server.py`.
3. Restart Claude and say: *"Check the status of my Capella model."*
