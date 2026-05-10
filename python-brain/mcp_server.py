"""
MCP Server for Capella Integration
This exposes Capella functionality to Claude Desktop
"""

from mcp.server import Server
from mcp.types import Tool, TextContent
from py4j.java_gateway import JavaGateway, GatewayParameters
import mcp.server.stdio
import asyncio
import sys
import os
import json
import time

# ── SAFETY: REDIRECT ALL PRINTS TO STDERR ───────────────────────────────────
# In MCP, stdout is RESERVED for JSON-RPC. Any library call or stray print
# that hits stdout will crash the server. We force all prints to stderr.
_original_print = print
def print(*args, **kwargs):
    if 'file' not in kwargs:
        kwargs['file'] = sys.stderr
    _original_print(*args, **kwargs)

# Add dashboard directory to path to import tracker
sys.path.append(os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "dashboard")))

try:
    from performance_tracker import tracker
except ImportError:
    # Optional dashboard not deployed alongside python-brain, use dummy tracker
    class DummyTracker:
        def transaction(self, *args, **kwargs):
            import contextlib
            @contextlib.contextmanager
            def _dummy_ctx():
                yield
            return _dummy_ctx()
        def __getattr__(self, name):
            def _dummy(*args, **kwargs):
                pass
            return _dummy
    tracker = DummyTracker()

# Optional: Validation Dashboard DB (writes history for every validate_model call)
try:
    sys.path.append(os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "validation_dashboard")))
    from db import init_db as _init_val_db, insert_run as _insert_val_run
    _init_val_db()
    _validation_db_ok = True
except Exception:
    _validation_db_ok = False

# Force UTF-8 output encoding on Windows (PowerShell defaults to cp1252/cp1256
# which cannot encode emoji characters returned by Capella Java methods).
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
if hasattr(sys.stderr, "reconfigure"):
    sys.stderr.reconfigure(encoding="utf-8", errors="replace")

from control_layer.engine import ControlLayerEngine

# Initialize MCP Server
app = Server("capella-mcp")

# Connect to Java Gateway (will be initialized in main)
gateway = None
hands = None
control_layer = None

@app.list_tools()
async def list_tools() -> list[Tool]:
    """List available Capella tools with dynamic rule injection"""
    tools = [
        # ── PRIORITY 0: CONNECTION CHECK ─────────────────────────────────────────
        Tool(
            name="ping",
            description="[CALL FIRST — ALWAYS] Test the connection to Capella. Call this before any other tool to verify the Java bridge is alive.",
            inputSchema={"type": "object", "properties": {}}
        ),
        # ── PRIORITY 1: CONNECTION & SESSION SETUP ──────────────────────────────
        Tool(
            name="create_project",
            description="[CALL SECOND if building a new model] Create a new Capella project with default settings.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] The name of the new project to create."}
                }
            }
        ),
        Tool(
            name="open_session",
            description="[CALL SECOND if opening an existing model] Open a specific Capella project (session) by name.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] The name of the project in the Capella Project Explorer"}
                }
            }
        ),
        Tool(
            name="close_session",
            description="[SESSION MANAGEMENT] Close a specific Capella project (session) by name.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] The name of the project to close in Capella."}
                }
            }
        ),
        Tool(
            name="list_sessions",
            description="[SESSION MANAGEMENT] List all currently open Capella project sessions.",
            inputSchema={"type": "object", "properties": {}}
        ),

        # ── PRIORITY 2: CORE MODELLING TOOLS ────────────────────────────────────
        Tool(
            name="create_logical_component",
            description="Create a new logical component in the active Capella model (LAB layer)",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the logical component to create"}
                }
            }
        ),

        Tool(
            name="create_physical_actor",
            description="Create a proper Physical Actor in PA, optionally realize a Logical Actor.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the Physical Actor to create"},
                    "logical_actor_name": {"type": "string", "description": "Optional Logical Actor to realize"},
                    "diagram_name": {"type": "string", "description": "Optional PAB diagram name for visualization"}
                }
            }
        ),
        Tool(
            name="refresh_diagrams",
            description="Force refresh all open diagrams in Capella to show recent changes",
            inputSchema={"type": "object", "properties": {}}
        ),
        Tool(
            name="create_lab_diagram",
            description="Create a new Logical Architecture Blank (LAB) diagram.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the new diagram"},
                    "target_component_names": {"type": "string", "description": "Comma-separated names of Logical Components"}
                }
            },
        ),
        Tool(
            name="validate_model",
            description="Run Capella model validation rules. Optionally scope to a specific layer (SA, LA, PA).",
            inputSchema={
                "type": "object",
                "properties": {
                    "layer": {
                        "type": "string",
                        "description": "Optional: Scope validation to a layer ('SA', 'LA', 'PA' or 'WHOLE'). Default is WHOLE.",
                        "enum": ["SA", "LA", "PA", "WHOLE"]
                    }
                }
            }
        ),
        Tool(
            name="create_pab_diagram",
            description="Create a new Physical Architecture Blank (PAB) diagram.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the new PAB diagram"},
                    "target_node_names": {"type": "string", "description": "Optional Node PC names."}
                }
            }
        ),
        Tool(
            name="create_node_pc",
            description="Create a new Node PC (Physical Component with NODE nature).",
            inputSchema={
                "type": "object",
                "properties": {
                    "diagram_name": {"type": "string", "description": "[REQUIRED] Name of the PAB diagram"},
                    "parent_node_name": {"type": "string", "description": "Optional parent Node."},
                    "name": {"type": "string", "description": "[REQUIRED] Name of the new Node PC"}
                }
            }
        ),
        Tool(
            name="create_behaviour_node_pc",
            description="Create a new Behaviour Node PC. [WARNING] Do NOT use this if you ran transition_entire_layer(LA_TO_PA). Transitioning brings your Logical Components down as Behaviour PCs automatically. Instead of creating new ones here, use deploy_behavior_pc with the names of your translated Logical Components.",
            inputSchema={
                "type": "object",
                "properties": {
                    "diagram_name": {"type": "string", "description": "[REQUIRED] Name of the PAB diagram"},
                    "parent_node_name": {"type": "string", "description": "[REQUIRED] Parent Node PC name"},
                    "name": {"type": "string", "description": "[REQUIRED] Name of the new Behaviour Node PC"}
                }
            }
        ),
        Tool(
            name="get_model_info",
            description="Get information about the current Capella model.",
            inputSchema={"type": "object", "properties": {}}
        ),
        Tool(
            name="get_model_elements",
            description="[KNOWLEDGE] Get a JSON dictionary of all existing actors, components, and functions across the System Analysis (SA), Logical Architecture (LA), and Physical Architecture (PA) layers. ALWAYS use this to check for existing elements before creating new ones to avoid duplicates and ensure you reuse components properly.",
            inputSchema={"type": "object", "properties": {}}
        ),
        Tool(
            name="mock_testing_python_testbench",
            description="Mock tool for testbench validation.",
            inputSchema={"type": "object", "properties": {}}
        ),
        Tool(
            name="create_system_actor",
            description="Create a new System Actor (SA layer).",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the system actor"}
                }
            }
        ),
        Tool(
            name="create_system_function",
            description="Create a new System Function (SA layer).",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the system function"}
                }
            }
        ),
        Tool(
            name="allocate_system_function",
            description="Allocate a System Function to a System Component (SA layer).",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {"type": "string", "description": "[REQUIRED] Name of the system function"},
                    "component_name": {"type": "string", "description": "[REQUIRED] Name of the system component"}
                }
            }
        ),
        Tool(
            name="create_sab_diagram",
            description="Create a new System Architecture Blank (SAB) diagram.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the new SAB diagram"},
                    "target_component_names": {"type": "string", "description": "Optional component names."}
                }
            },
        ),
        Tool(
            name="transition_system_function",
            description="Perform ARCADIA transition: System Function to Logical Function.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the System Function"}
                }
            }
        ),
        Tool(
            name="transition_system_actor",
            description="Perform ARCADIA transition: System Actor to Logical Actor.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the System Actor"}
                }
            }
        ),
        Tool(
            name="transition_logical_actor_to_physical",
            description="Perform ARCADIA transition: Logical Actor to Physical Actor.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the Logical Actor"}
                }
            }
        ),
        Tool(
            name="refresh_diagram",
            description="Force-refresh a specific diagram by name.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Exact name of the diagram"}
                }
            }
        ),
        Tool(
            name="list_logical_functions",
            description="Lists all Logical Functions in the LA layer.",
            inputSchema={"type": "object", "properties": {}}
        ),
        Tool(
            name="allocate_logical_function",
            description="Allocate a Logical Function to a Logical Component (LA layer).",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {"type": "string", "description": "[REQUIRED] Name of the Logical Function"},
                    "component_name": {"type": "string", "description": "[REQUIRED] Name of the Logical Component"}
                }
            }
        ),
        Tool(
            name="create_functional_exchange",
            description="Create a Functional Exchange between two functions.",
            inputSchema={
                "type": "object",
                "properties": {
                    "source_function_name": {"type": "string", "description": "[REQUIRED] Source function name"},
                    "target_function_name": {"type": "string", "description": "[REQUIRED] Target function name"},
                    "name": {"type": "string", "description": "[REQUIRED] Exchange display name"}
                }
            }
        ),
        Tool(
            name="create_component_exchange",
            description="Create a Component Exchange between two components.",
            inputSchema={
                "type": "object",
                "properties": {
                    "source_component_name": {"type": "string", "description": "[REQUIRED] Source component name"},
                    "target_component_name": {"type": "string", "description": "[REQUIRED] Target component name"},
                    "name": {"type": "string", "description": "[REQUIRED] Exchange name"}
                }
            }
        ),
        Tool(
            name="create_capability",
            description="[VALIDATION] Create a System Analysis Capability.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Capability name"}
                }
            }
        ),
        Tool(
            name="involve_actor_in_capability",
            description="[VALIDATION] Involve a System Actor in a Capability.",
            inputSchema={
                "type": "object",
                "properties": {
                    "capability_name": {"type": "string", "description": "[REQUIRED] Name of the Capability"},
                    "actor_name": {"type": "string", "description": "[REQUIRED] Name of the Actor to involve"}
                }
            }
        ),
        Tool(
            name="create_mission",
            description="[VALIDATION] Create a Mission and triple-lock it to a Capability.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Mission name"},
                    "capabilityName": {"type": "string", "description": "[REQUIRED] Target Capability name"}
                }
            }
        ),
        Tool(
            name="create_scenario",
            description="[VALIDATION] Create an Exchange Scenario [ES] under a Capability.",
            inputSchema={
                "type": "object",
                "properties": {
                    "capabilityName": {"type": "string", "description": "[REQUIRED] Target Capability name"},
                    "scenarioName": {"type": "string", "description": "[REQUIRED] Scenario name"}
                }
            }
        ),
        Tool(
            name="set_component_exchange_kind",
            description="[VALIDATION] Set a Component Exchange kind (e.g. 'FLOW').",
            inputSchema={
                "type": "object",
                "properties": {
                    "exchange_name": {"type": "string", "description": "[REQUIRED] Name of the ComponentExchange"},
                    "kind_literal": {"type": "string", "description": "[REQUIRED] Kind literal"}
                }
            }
        ),
        Tool(
            name="create_physical_link",
            description="Create a Physical Link (hardware wire) between two Node PCs.",
            inputSchema={
                "type": "object",
                "properties": {
                    "source_node_name": {"type": "string", "description": "[REQUIRED] Source Node PC"},
                    "target_node_name": {"type": "string", "description": "[REQUIRED] Target Node PC"},
                    "name": {"type": "string", "description": "[REQUIRED] Physical link name"}
                }
            }
        ),
        Tool(
            name="transition_entire_layer",
            description="Bulk ARCADIA transition between layers (e.g. SA_TO_LA).",
            inputSchema={
                "type": "object",
                "properties": {
                    "direction": {"type": "string", "enum": ["SA_TO_LA", "LA_TO_PA"], "description": "[REQUIRED] Direction"}
                }
            }
        ),
        Tool(
            name="allocate_functional_exchange",
            description="Allocate a Functional Exchange to a Component Exchange.",
            inputSchema={
                "type": "object",
                "properties": {
                    "functional_exchange_name": {"type": "string", "description": "[REQUIRED] Name of the Functional Exchange"},
                    "component_exchange_name": {"type": "string", "description": "[REQUIRED] Name of the Component Exchange"}
                }
            }
        ),
        Tool(
            name="deploy_behavior_pc",
            description="Deploy a Behavior PC (software) onto a Node PC (hardware). If you used transition_entire_layer(LA_TO_PA), your Logical Components were translated into Behavior PCs. Use those exact names here.",
            inputSchema={
                "type": "object",
                "properties": {
                    "behavior_pc_name": {"type": "string", "description": "[REQUIRED] Name of the software component"},
                    "node_pc_name": {"type": "string", "description": "[REQUIRED] Name of the hardware board"}
                }
            }
        ),
        Tool(
            name="create_physical_function",
            description="Create a new Physical Function.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the new Physical Function"}
                }
            }
        ),
        Tool(
            name="allocate_physical_function",
            description="Allocate a Physical Function to a Behaviour PC.",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {"type": "string", "description": "[REQUIRED] Name of the Physical Function"},
                    "component_name": {"type": "string", "description": "[REQUIRED] Name of the Behaviour PC"}
                }
            }
        ),
        Tool(
            name="realize_logical_component",
            description="Realize a Logical Component into a Physical Component (PA layer). This is essential for clean ARCADIA validation to link hardware/software nodes to their logical definitions.",
            inputSchema={
                "type": "object",
                "properties": {
                    "physical_component_name": {"type": "string", "description": "[REQUIRED] Name of the Physical Component (Node or Behaviour PC)"},
                    "logical_component_name": {"type": "string", "description": "[REQUIRED] Name of the Logical Component to realize"}
                },
                "required": ["physical_component_name", "logical_component_name"]
            }
        ),
        Tool(
            name="list_physical_functions",
            description="Lists all Physical Functions in the PA layer.",
            inputSchema={"type": "object", "properties": {}}
        ),
        Tool(
            name="list_physical_components",
            description="Lists all Physical Components (Node/Behaviour PCs).",
            inputSchema={"type": "object", "properties": {}}
        ),
        # ── BATCH ACCUMULATION TOOLS ──────────────────────────────────────
        Tool(
            name="begin_batch",
            description=(
                "[BATCH MODE] Start accumulation mode. All subsequent tool calls will be "
                "buffered (not executed) until end_batch is called. Use this for complex "
                "multi-step operations that need to be validated and executed as one "
                "atomic transaction in a single Py4J round-trip."
            ),
            inputSchema={"type": "object", "properties": {}}
        ),
        Tool(
            name="end_batch",
            description=(
                "[BATCH MODE] Flush all buffered operations as a single validated batch "
                "transaction. Must be called after begin_batch. All buffered ops are checked "
                "for prerequisites, ordering, and layer isolation, then executed atomically "
                "in one round-trip to Java."
            ),
            inputSchema={
                "type": "object",
                "properties": {
                    "skip_refresh": {
                        "type": "boolean",
                        "description": "If true, skip UI diagram refresh after execution (faster)."
                    }
                }
            }
        ),
        Tool(
            name="force_end_batch",
            description=(
                "[BATCH MODE - EMERGENCY] Discard all buffered operations without executing "
                "them and reset batch state. Use only if you need to cancel a batch or "
                "recover from a stuck accumulation state."
            ),
            inputSchema={"type": "object", "properties": {}}
        ),
        # ── PERFORMANCE: MERGED TOOLS ──────────────────────────────────────
        Tool(
            name="create_and_allocate_physical_function",
            description="[MERGED] Create and allocate a Physical Function in one call.",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {"type": "string", "description": "[REQUIRED] Name of function"},
                    "component_name": {"type": "string", "description": "[REQUIRED] Name of Behaviour PC"}
                },
                "required": ["function_name", "component_name"]
            }
        ),

        Tool(
            name="setup_sa_layer",
            description="[WORKFLOW] Setup multiple actors and functions in 1 round-trip.",
            inputSchema={
                "type": "object",
                "properties": {
                    "actors": {"type": "string", "description": "CSV of actors"},
                    "functions": {"type": "string", "description": "CSV of 'Fn:Actor'"},
                    "exchanges": {"type": "string", "description": "Optional exchanges"}
                }
            }
        ),
        # ── SECURITY-SCOPED MODEL CLEANUP ─────────────────────────────────
        Tool(
            name="delete_orphaned_element",
            description=(
                "[CLEANUP - RESTRICTED] Permanently deletes a named element ONLY if it is a "
                "true orphan (zero functional exchanges, component exchanges, allocations, or "
                "realizations). The Java backend enforces this — you cannot override it. "
                "PREFER mark_as_deprecated when uncertain. Works across SA, LA, and PA layers."
            ),
            inputSchema={
                "type": "object",
                "properties": {
                    "element_name": {"type": "string", "description": "[REQUIRED] Exact name of the orphaned element to delete"}
                },
                "required": ["element_name"]
            }
        ),
        Tool(
            name="mark_as_deprecated",
            description=(
                "[CLEANUP - SAFE] Soft-deletes an element by renaming it with a [DEPRECATED] "
                "prefix and moving it to a 'Deprecated' sub-package inside its layer. "
                "Nothing is permanently deleted — a human engineer can review and restore or "
                "hard-delete from that folder. ALWAYS prefer this over delete_orphaned_element "
                "when in doubt. Works across SA, LA, and PA layers."
            ),
            inputSchema={
                "type": "object",
                "properties": {
                    "element_name": {"type": "string", "description": "[REQUIRED] Exact name of the element to mark as deprecated"}
                },
                "required": ["element_name"]
            }
        ),
        # ── STANDARDS & GUIDELINES ──────────────────────────────────────
        Tool(
            name="get_modeling_standards",
            description="[MANDATORY CHECK] Returns the full text of the MODERN_CAPELLA_STANDARDS.md file. Use this to ensure all your actions follow the Arcadia methodology and MCP safety limits.",
            inputSchema={"type": "object", "properties": {}}
        )
    ]
    return inject_standards_notice(tools)

# ── DYNAMIC RULES INJECTION & LIVE RELOAD ──────────────────────────────────
MODELING_STANDARDS = None
RULES_FILE_PATH = None
LAST_MOD_TIME = 0

def reload_standards_if_changed():
    """Reloads the rules file if its modification time has changed"""
    global MODELING_STANDARDS, LAST_MOD_TIME
    if not RULES_FILE_PATH or not os.path.exists(RULES_FILE_PATH):
        return
    
    try:
        current_mod_time = os.path.getmtime(RULES_FILE_PATH)
        if current_mod_time > LAST_MOD_TIME:
            with open(RULES_FILE_PATH, "r", encoding="utf-8") as f:
                MODELING_STANDARDS = f.read()
            LAST_MOD_TIME = current_mod_time
            print(f"[MCP SERVER] Standards reloaded from {RULES_FILE_PATH}", file=sys.stderr)
    except Exception as e:
        print(f"[MCP SERVER] Live reload failed: {e}", file=sys.stderr)

def inject_standards_notice(tools_list: list[Tool]) -> list[Tool]:
    """Appends a mandatory check notice to every tool description if rules are active"""
    reload_standards_if_changed()
    if not MODELING_STANDARDS:
        return tools_list
    
    notice = "\n[MANDATORY: Follow standards in get_modeling_standards]"
    for tool in tools_list:
        if tool.name != "get_modeling_standards":
            # Avoid duplicate notices if list_tools is called multiple times
            if notice not in tool.description:
                tool.description += notice
    return tools_list


@app.call_tool()
async def call_tool(name: str, arguments: dict) -> list[TextContent]:
    """Execute Capella operations with performance tracking"""
    global gateway, hands, control_layer
    start_time = time.time()

    if name == "ping":
        try:
            if hands is None:
                gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
                hands = gateway.entry_point
            result = hands.ping()
            total_ms = (time.time() - start_time) * 1000
            dummy_java = {"duration_ms": 1, "lock_ms": 0, "logic_ms": 1, "refresh_ms": 0}
            tracker.log_tool_execution("ping", total_ms, dummy_java, "SUCCESS", result)
            return [TextContent(type="text", text=f"{result}")]
        except Exception as e:
            hands = None
            total_ms = (time.time() - start_time) * 1000
            tracker.log_tool_execution("ping", total_ms, {"duration_ms": 0}, "ERROR", str(e))
            return [TextContent(type="text", text=f"Connection failed: {str(e)}")]

    if name == "mock_testing_python_testbench":
        return [TextContent(type="text", text="SUCCESS: mock_testing_python_testbench")]

    if hands is None:
        return [TextContent(type="text", text="ERROR: Not connected to Capella.")]

    if control_layer is None:
        control_layer = ControlLayerEngine(hands)

    if name == "get_modeling_standards":
        reload_standards_if_changed()
        if MODELING_STANDARDS:
            return [TextContent(type="text", text=MODELING_STANDARDS)]
        return [TextContent(type="text", text="ERROR: Modeling standards not loaded. Start server with --rules flag.")]

    # 🚀 INSTRUMENTED EXECUTION via Control Layer
    try:
        raw_result = await control_layer.execute_request(name, arguments)
        total_ms = (time.time() - start_time) * 1000
        
        # Scenario A: Result is a Batch JSON Array
        if raw_result.startswith("["):
            batch_data = json.loads(raw_result)
            for step in batch_data:
                res_msg = step.get("result", "")
                status = "ERROR" if res_msg.startswith("ERROR") else "SUCCESS"
                tracker.log_tool_execution(step.get("tool", "batch_step"), total_ms / len(batch_data), step, status, res_msg)
            return [TextContent(type="text", text=raw_result)]

        # Scenario B: Result is an Atomic JSON object
        if raw_result.startswith("{") and "\"result\":" in raw_result:
            data = json.loads(raw_result)
            res_msg = data.get("result", "")
            status = "ERROR" if res_msg.startswith("ERROR") else "SUCCESS"
            tracker.log_tool_execution(name, total_ms, data, status, res_msg)

            # Write to Validation Dashboard DB when validate_model succeeds
            if name == "validate_model" and _validation_db_ok and status == "SUCCESS":
                try:
                    from datetime import datetime
                    v = json.loads(res_msg)
                    _insert_val_run(
                        timestamp   = datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
                        status      = v.get("status", "UNKNOWN"),
                        total       = v.get("total", 0),
                        errors      = v.get("errors", 0),
                        warnings    = v.get("warnings", 0),
                        issues_json = v.get("issues", []),
                        source      = "mcp",
                    )
                except Exception:
                    pass  # Never let DB write break the MCP response

            return [TextContent(type="text", text=res_msg)]

        # Scenario C: Plain text (Buffered or Special tools)
        status = "ERROR" if raw_result.startswith("ERROR") or raw_result.startswith("TRANSACTION FAILED") else "SUCCESS"
        tracker.log_tool_execution(name, total_ms, {"duration_ms": 0}, status, raw_result)
        return [TextContent(type="text", text=raw_result)]

    except Exception as e:
        total_ms = (time.time() - start_time) * 1000
        tracker.log_tool_execution(name, total_ms, {"duration_ms": 0}, "ERROR", str(e))
        return [TextContent(type="text", text=f"ERROR: {str(e)}")]

async def main():
    """Main entry point with argparse for rules injection"""
    global gateway, hands, control_layer, MODELING_STANDARDS, RULES_FILE_PATH
    
    import argparse
    parser = argparse.ArgumentParser(description="Capella MCP Server")
    parser.add_argument("--rules", type=str, help="Path to methodology standards file (e.g. MODERN_CAPELLA_STANDARDS.md)")
    args, unknown = parser.parse_known_args()

    if args.rules:
        RULES_FILE_PATH = args.rules
        print(f"[MCP SERVER] Attempting to load rules from: {args.rules}", file=sys.stderr)
    else:
        # 🛡️ FAIL-SAFE FALLBACK: If IDE fails to pass the flag, look in the project root
        DEFAULT_PATH = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "MODERN_CAPELLA_STANDARDS.md"))
        print(f"[MCP SERVER] No --rules flag. Falling back to default: {DEFAULT_PATH}", file=sys.stderr)
        RULES_FILE_PATH = DEFAULT_PATH

    try:
        if not os.path.exists(RULES_FILE_PATH):
            print(f"[MCP SERVER] ERROR: Rules file not found at {RULES_FILE_PATH}", file=sys.stderr)
        else:
            with open(RULES_FILE_PATH, "r", encoding="utf-8") as f:
                MODELING_STANDARDS = f.read()
            # Initialize modification time for live reload
            LAST_MOD_TIME = os.path.getmtime(RULES_FILE_PATH)
            print(f"[MCP SERVER] SUCCESS: {len(MODELING_STANDARDS)} bytes loaded.", file=sys.stderr)
    except Exception as e:
        print(f"[MCP SERVER] FATAL: Failed to read rules: {e}", file=sys.stderr)

    print("[MCP SERVER] Starting...", file=sys.stderr)
    try:
        gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
        hands = gateway.entry_point
        control_layer = ControlLayerEngine(hands)
        
        # ── JVM WARM-UP ──────────────────────────────────────────────────────
        # Fire rapid pings to force JIT compilation of the Py4J serialization
        # pipeline and Java reflection paths. This eliminates the cold-start
        # penalty (~3-4s) that would otherwise hit the first real tool call.
        print("[MCP SERVER] Warming up JVM (3 pings)...", file=sys.stderr)
        for i in range(3):
            try:
                t0 = time.time()
                result = hands.ping()
                elapsed = (time.time() - t0) * 1000
                clean_result = str(result).replace("🎯", "").strip()
                print(f"  Ping {i+1}/3: {elapsed:.0f}ms -> {clean_result}", file=sys.stderr)
            except Exception as e:
                print(f"  Ping {i+1}/3: FAILED -> {e}", file=sys.stderr)
        print("[MCP SERVER] Warm-up complete. Ready for Claude.", file=sys.stderr)

        async with mcp.server.stdio.stdio_server() as (read_stream, write_stream):
            await app.run(read_stream, write_stream, app.create_initialization_options())
    except Exception as e:
        print(f"[MCP SERVER] FATAL: {e}", file=sys.stderr)

if __name__ == "__main__":
    asyncio.run(main())
