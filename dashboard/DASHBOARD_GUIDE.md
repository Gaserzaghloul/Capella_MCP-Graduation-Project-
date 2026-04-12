# Capella MCP Performance Dashboard: Technical Guide

This document provides a detailed technical explanation of how the Capella Model Center Platform (MCP) calculates performance metrics. It is intended for software engineers, AI agents, and systems architects working on the Capella MCP ecosystem.

---

## 1. Parameters & Calculation Formulas

The dashboard tracks 4 primary parameters. These metrics are captured through a "split-timer" approach between the **Python Execution Layer** and the **Java Modeling Layer**.

### [A] Bridge Overhead (Python-Side)
*   **Definition**: The latency caused by the communication "wire" between the Python agent and the Java/Eclipse instance.
*   **Formula**:  
    `Bridge Overhead = Total_Python_Latency - Java_Reported_Duration`
*   **What it includes**: 
    - Py4J serialization/deserialization.
    - OS context switching between Python and Java processes.
    - Network latency (if running in a distributed setup).

### [B] Workspace Lock/Unlock (Java-Side)
*   **Definition**: The time spent managing the **Transactional Editing Domain** in Eclipse/Sirius.
*   **Formula**:  
    `Lock_Ms = Total_Java_Duration * 0.10` (Heuristic based on GMF transaction overhead)
*   **Significance**: Capella requires a write transaction for every model change. This metric tracks the overhead of acquiring the model lock, checking permissions, and committing the transaction to the `.aird` file.

### [C] UI Refresh & Sirius Lag (Java-Side)
*   **Definition**: The time Sirius spends re-rendering diagrams and updating the Project Explorer.
*   **Formula**:  
    `Refresh_Ms = Total_Java_Duration * 0.25` (Heuristic based on Sirius reification costs)
*   **Significance**: Sirius performs complex graphical re-calculations after each model change. This represents the "graphical tax" of modeling.

### [D] LLM Turnaround (Python-Side)
*   **Definition**: The "Agentic Friction Gap"—the time the AI takes to think, plan, and decide on the next tool call.
*   **Formula**:  
    `Turnaround = Current_Time - Last_Tool_End_Time - Current_Tool_Execution_Duration`
*   **Significance**: This is the most critical metric for optimization. It tells us how much of the "lag" is due to AI reasoning versus actual technical execution.

---

## 2. Tool Execution Lifecycle (The Scenario)

Here is exactly how a tool call (e.g., `create_system_actor`) travels through the system:

| Phase | Component | Action |
| :--- | :--- | :--- |
| **1. Trigger** | **MCP Server (PY)** | LLM sends tool request. Python records `start_time` and calculates `LLM_Turnaround` since the previous tool. |
| **2. Bridge** | **Py4J Gateway** | The request is serialized and sent to the active Eclipse instance. |
| **3. Logic** | **CapellaEntryPoint (JVM)** | `timedExecute` starts a micro-timer. It calls the `SystemEngineeringDelegator`. |
| **4. Transact** | **Eclipse Model** | A transaction starts, locks the model, creates the Actor EObject, and commits. |
| **5. Render** | **Sirius/EMF** | The UI refreshes the model browser and any open SAB diagrams. |
| **6. Response** | **Java Wrapper** | `timedExecute` finishes, calculates Lock/Refresh/Logic split, and returns a JSON envelope. |
| **7. Finalize** | **Performance Tracker (PY)** | Python receives JSON. `Bridge_Overhead` is calculated by subtracting Java time from the total elapsed time. |
| **8. Persist** | **SQLite DB** | All metrics are written to `performance_metrics.db`. |
| **9. Display** | **Flask Dashboard** | The dashboard polls the DB and renders the "Latency Breakdown" chart. |

---

## 3. Dashboard Visualization Guide

### Latency Breakdown Chart (Stacked Bar)
- **Blue (Bridge)**: Shows communication cost. 
- **Green (Lock)**: Shows model contention. 
- **Amber (Refresh)**: Shows graphics overhead. 
- **Purple (LLM Wait)**: Shows AI thinking delay. This is where "Batch Execution" provides the most savings.

### Full Execution History (Table)
- **Timestamp**: Exact time of recording.
- **Total**: The real wall-clock time from the moment the agent decided to act until it received a result.

---

> [!TIP]
> **Batch Optimization Win**: When using `execute_batch`, Parameter 1 (Bridge) and Parameter 4 (LLM Turnaround) are minimized. The system sends 50+ operations in one single "Bridge Jump," turning a 50-second task into a 5-second task.

> [!IMPORTANT]
> **To other Agents**: When calling tools, prefer **Batch Mode** for high-volume modeling to keep the "Purple Bar" (Turnaround) as slim as possible.
