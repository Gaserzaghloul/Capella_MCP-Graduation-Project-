# Capella MCP Bridge: Team Development Guide

This guide documents the architecture and setup for the Capella-MCP bridge, enabling developers to replicate or extend the current work.

## 🏗️ Architecture Overview

The system consists of two main parts:
1. **Java Plugin (`org.capella.mcp.hands`)**: An Eclipse plugin that runs inside the Capella application. It starts a **Py4J Gateway Server** and facilitates real-time model manipulation.
2. **Python Server (`python-brain`)**: A Python application that communicates with the Java plugin via Py4J to send commands (e.g., "Create a component").

## 🛠️ Environment Setup

To run or build this project, you need:
*   **Capella 6.0.0** (or compatible 6.x version).
*   **Java 17** (Ensure your Eclipse `bin` and `plugin` execution environments match).
*   **Eclipse RCP 2021-06** (for plugin development).
*   **Py4J**: The Java plugin includes `py4j-0.10.9.7.jar` in its `lib/` folder.

## 📦 Critical Dependencies (MANIFEST.MF)

If you are setting up the project from scratch, ensure your `META-INF/MANIFEST.MF` includes these core bundles:
*   `org.polarsys.capella.core.data.gen`: Base Capella model types.
*   `org.polarsys.capella.common.ef`: Execution framework for transactions.
*   `org.polarsys.capella.common.helpers`: General utilities.
*   `org.eclipse.sirius`: Session management.
*   `org.eclipse.emf.transaction`: Recording commands.

## 💻 Key Implementation Details

### 1. Py4J Gateway (Activator.java)
The plugin starts the gateway on port `25333` during startup.
```java
gatewayServer = new GatewayServer(new CapellaEntryPoint(), 25333);
gatewayServer.start();
```

### 2. Transaction Management (CapellaEntryPoint.java)
Modern Capella requires all model modifications to happen within a transaction. We use `AbstractCommand` or `RecordingCommand` via the `ExecutionManager`.

### 3. Model Traversal
To find the Logical Architecture (or any other layer), we navigate from the `Project` root through `SystemEngineering`:
1.  Get `Session` from `SessionManager`.
2.  Get `semanticResource` from session.
3.  Root = `Resource.getContents().get(0)` (The Project).
4.  Navigate: `Project` -> `OwnedArchitectures` -> `LogicalArchitecture`.

## 🚀 How to Run
1.  **Host Eclipse**: Import the `org.capella.mcp.hands` project.
2.  **Project -> Clean**: Ensure no stale build artifacts.
3.  **Run As -> Eclipse Application**: This launches a "Runtime Workbench" (a fresh Capella instance).
4.  **In Runtime Capella**: Open a project.
5.  **Python**: Run `python mcp_server.py` or `python test_connection.py`.

## ⚠️ Common Pitfalls
*   **Bundle Resolution**: If a package (like `la` or `modellelements`) doesn't resolve, check if the `.gen` bundles are present in the target platform.
*   **Thread Safety**: Always wrap model edits in an `ExecutionManager.execute(...)` call.
*   **Session State**: The plugin targets the *Active* session. Ensure a project is open before calling API methods.
