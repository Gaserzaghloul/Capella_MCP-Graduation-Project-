# 🏆 Capella MCP: Real Project Master Blueprint

This document is the definitive guide for the graduation project, consolidating all architectural decisions, troubleshooting fixes, and workspace rules.

---

## 1. Workspace & Eclipse Configuration

### 💻 Host Eclipse (Development)
- **Refresh & Clean:** Always perform **F5 (Refresh)** and **Project -> Clean** after manual file system changes.
- **Update Classpath:** If red markers appear despite `MANIFEST.MF` being correct, use **Plug-in Tools -> Update Classpath**.
- **Java Version:** Ensure the project is set to **Java 17**.

### 🚀 Runtime Workbench (Target)
- **Perspective:** Always use the **Capella Perspective**.
- **Views:** If things go missing, use **Window -> Perspective -> Reset Perspective**.
- **Session Activation:** Double-click the **`.aird`** file and click **Yes**. The bridge requires an active session.

---

## 2. Java Bridge "Golden Rules"

### 🧱 Code Patterns
- **Model Traversal:** Use the robust search loop (iterating all semantic resources) to find the `Project` root, bypassing metadata layers.
- **Transactions:** Wrap modifications in a `RecordingCommand`.
- **Persistence:** Call `session.save(new NullProgressMonitor())` to sync the UI.

---

## 🖼️ 3. Visualizing Changes (Diagrams)

When the Python script creates a component, it adds it to the **Model Hierarchy**. To see it in a diagram:

1.  **Open a Diagram:** Double-click a diagram (e.g., `[LAB]`) in the **Capella Project Explorer**.
2.  **Add to Diagram:**
    *   Find your new component in the tree.
    *   **Drag and Drop** it onto the diagram canvas.
3.  **Live Updates:** If you already have a diagram open, right-click the diagram background and select **Refresh** (or use the Refresh button in the toolbar) to see if synchronization has occurred.

---

## 🛠️ 4. Troubleshooting & Error Resolutions

| Error Message | Root Cause | Solution |
| :--- | :--- | :--- |
| `No Sirius sessions found` | No `.aird` file is open in the Runtime Workbench. | Double-click the `.aird` file in the second window. |
| `ClassCastException: MetadataImpl...` | Code assumed the first element was `Project`. | Use the "Robust Traversal" pattern (check all resource contents). |
| `Bundle cannot be resolved` | Missing dependency in `MANIFEST.MF`. | Ensure `org.polarsys.capella.core.data.gen` is in `Require-Bundle`. |
| `getURI() is undefined` | Incorrect method call on `Session`. | Use `session.getSessionResource().getURI()`. |
| `Py4JNetworkException` | The Port (25333) is blocked or the bridge isn't running. | Ensure Runtime Workbench is open and "Ghost Hand" ASCII art is in console. |
| Red error markers in Java | Eclipse is out of sync with disk. | Right-click Project -> **Refresh**, then **Clean**. |

---

## 5. Next Project Steps
1.  **Clone the Bridge:** Copy the `capella-hands` and `python-brain` folders.
2.  **Initialize Capella:** Create a new model in the Runtime Workbench.
3.  **Verify Link:** Run `test_connection.py`.
4.  **Connect Claude:** Link the Python bridge to Claude Desktop for natural language control.
