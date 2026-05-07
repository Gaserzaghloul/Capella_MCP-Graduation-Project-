# MODERN CAPELLA STANDARDS (SOURCE OF TRUTH)

> [!IMPORTANT]
> **AGENT DISCOVERY RULE**: If you see this file in the workspace, you MUST call `get_modeling_standards` before your first response or action. This is the only way to ensure you have the latest Arcadia constraints and MCP safety limits.

## 1. Core Methodology: ARCADIA
- **Layer Isolation**: 
  - System Analysis (SA) -> Logical Architecture (LA) -> Physical Architecture (PA).
  - DO NOT skip layers.
  - DO NOT create Physical Components before Logical Components exist.
- **Topological Ordering**: 
  - Actors/Components -> Functions -> Allocations -> Exchanges -> Diagrams.
- **Validation**: 
  - Call `validate_model` after every major layer completion.

## 2. MCP Operational Invariants
- **Connection**: ALWAYS call `ping` first to verify the Java bridge.
- **Safety Limits**: 
  - Maximum Tool Calls: **100** (Strict).
  - If you hit an `ABORT` state during diagram creation, call `refresh_diagrams` before retrying.
- **Batching**: `begin_batch` and `end_batch` are forbidden for this stress test unless explicitly requested.

## 3. Agent-Specific Instructions
### Gemini (Antigravity)
- Use Powershell for commands.
- The MCP config is located at `C:\Users\dolab\.gemini\antigravity\mcp_config.json`.
### Claude (Cursor)
- Use "Composer" mode for bulk structural changes.
- Ensure the project is indexed before starting.
