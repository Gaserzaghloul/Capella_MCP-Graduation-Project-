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
    """List available Capella tools"""
    return [
        # ── PRIORITY 1: CONNECTION & SESSION SETUP ──────────────────────────────
        # These tools MUST be called first in every session. Claude should always
        # ping, create/open a project, and open a session before any modelling work.
        Tool(
            name="ping",
            description="[CALL FIRST] Verify the connection to Capella is alive. Always call this before any other tool to confirm the gateway is ready.",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),
        Tool(
            name="create_project",
            description="[CALL SECOND if building a new model] Create a new Capella project with default settings (System Engineering, Operational Analysis, Physical Architecture enabled).",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] The name of the new project to create."
                    }
                }
            }
        ),
        Tool(
            name="open_session",
            description="[CALL SECOND if opening an existing model] Open a specific Capella project (session) by name. Use this to switch between active models.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] The name of the project in the Capella Project Explorer (e.g., 'Library')"
                    }
                }
            }
        ),
        Tool(
            name="close_session",
            description="[SESSION MANAGEMENT] Close a specific Capella project (session) by name. Use this to clean up memory when done working on a model.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] The name of the project to close in Capella."
                    }
                }
            }
        ),
        Tool(
            name="list_sessions",
            description="[SESSION MANAGEMENT] List all currently open Capella project sessions and determine which one is marked as active.",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),

        # ── PRIORITY 2: CORE MODELLING TOOLS ────────────────────────────────────
        Tool(
            name="create_logical_component",
            description="Create a new logical component in the active Capella model (LAB layer)",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the logical component to create"
                    }
                }
            }
        ),
        Tool(
            name="create_physical_component",
            description="Create a new physical component in the active Capella model (PAB layer). Requires an open session.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new physical component"
                    }
                }
            }
        ),
        Tool(
            name="create_physical_actor",
            description="Create a proper Physical Actor in PA, optionally realize a Logical Actor, and optionally place it on a PAB diagram.",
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
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),
        Tool(
            name="create_lab_diagram",
            description="Create a new Logical Architecture Blank (LAB) diagram and automatically populate it with one or more components and their functions. Components are nested within the root 'Logical System'.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Name of the new diagram"},
                    "target_component_names": {"type": "string", "description": "Comma-separated names of Logical Components to show on the diagram (e.g. 'LogicalNavSystem, LogicControl')"}
                }
            },
        ),
        Tool(
            name="create_pab_diagram",
            description="Create a new Physical Architecture Blank (PAB) diagram and automatically populate it with all Node PCs (yellow), Behaviour PCs (blue) nested inside their parent nodes, allocated Physical Functions, and all exchanges/physical links.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new PAB diagram"
                    },
                    "target_node_names": {
                        "type": "string",
                        "description": "Optional. Comma-separated names of Node PCs to show. If omitted, all nodes are shown."
                    }
                }
            }
        ),
        Tool(
            name="create_node_pc",
            description="Create a new Node PC (Physical Component with NODE nature) in the active Capella project and visualize it on a diagram.",
            inputSchema={
                "type": "object",
                "properties": {
                    "diagram_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the PAB diagram to add the Node PC to"
                    },
                    "parent_node_name": {
                        "type": "string",
                        "description": "Optional. Name of the existing Node PC to place this new node inside. If empty, the node is created at the root level."
                    },
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new Node PC"
                    }
                }
            }
        ),
        Tool(
            name="create_behaviour_node_pc",
            description="Create a new Behaviour Node PC (Physical Component with BEHAVIOR nature) inside an existing Node PC and visualize it on a diagram.",
            inputSchema={
                "type": "object",
                "properties": {
                    "diagram_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the PAB diagram to add the Behaviour Node PC to"
                    },
                    "parent_node_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the existing parent Node PC to contain this behaviour node"
                    },
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new Behaviour Node PC"
                    }
                }
            }
        ),
        Tool(
            name="get_model_info",
            description="Get information about the current Capella model and active sessions",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),
        Tool(
            name="mock_testing_python_testbench",
            description="Mock tool for testbench validation. Does nothing except print and return a success message.",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),
        Tool(
            name="create_system_actor",
            description="Create a new System Actor in the active Capella model (SA layer). Actors are essential for ARCADIA transitions.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the system actor to create (e.g. 'User', 'Sensor')"
                    }
                }
            }
        ),
        Tool(
            name="create_system_function",
            description="Create a new System Function in the active Capella model (SA layer)",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the system function to create"
                    }
                }
            }
        ),
        Tool(
            name="allocate_system_function",
            description="Allocate a System Function to a System Component in the active Capella model (SA layer)",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the system function"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the system component to allocate it to"
                    }
                }
            }
        ),
        Tool(
            name="create_sab_diagram",
            description="Create a new System Architecture Blank (SAB) diagram and automatically populate it with System Components and their allocated functions. If target_component_names is omitted, ALL sub-components are shown. Actors and their functions are always included.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new SAB diagram"
                    },
                    "target_component_names": {
                        "type": "string",
                        "description": "Optional. Comma-separated names of System Components to show (e.g. 'NavSystem, Control'). If omitted, all sub-components are shown."
                    }
                }
            },
        ),
        Tool(
            name="transition_system_function",
            description="Perform an automated ARCADIA transition of a System Function (from SA) to a Logical Function (in LA).",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the System Function to transition"
                    }
                }
            }
        ),
        Tool(
            name="transition_system_actor",
            description="Perform an automated ARCADIA transition of a System Actor (from SA) to a Logical Actor (in LA).",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the System Actor to transition"
                    }
                }
            }
        ),
        Tool(
            name="transition_logical_actor_to_physical",
            description="Perform an automated ARCADIA transition of a Logical Actor (LA) to a Physical Actor (PA).",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Logical Actor to transition"
                    }
                }
            }
        ),
        Tool(
            name="refresh_diagram",
            description="Force-refresh a specific diagram by name. Use this after allocating functions so they appear visually inside their component in the SAB/LAB diagram.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Exact name of the diagram to refresh (e.g. 'Nav SAB')"
                    }
                }
            }
        ),
        Tool(
            name="list_logical_functions",
            description="Lists all Logical Functions in the Logical Architecture layer. Use this to verify that transition_system_function created logical functions successfully.",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),
        Tool(
            name="allocate_logical_function",
            description="Allocate a Logical Function to a Logical Component (LA layer). Use this after transitioning system functions to assign them to logical components.",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Logical Function"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Logical Component to allocate it to"
                    }
                }
            }
        ),

        # ── PHASE 1: WIRING ──────────────────────────────────────────────────────
        Tool(
            name="create_functional_exchange",
            description="Create a Functional Exchange (green data-flow arrow) between two functions. Works across System Analysis and Logical Architecture layers. Also supports Actor-to-System connections — just pass the actor's function as source.",
            inputSchema={
                "type": "object",
                "properties": {
                    "source_function_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the source function (where data comes FROM)"
                    },
                    "target_function_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the target function (where data goes TO)"
                    },
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Display name of the exchange (e.g. 'user target obj', 'heating command')"
                    }
                }
            }
        ),
        Tool(
            name="create_component_exchange",
            description="Create a Component Exchange (blue communication arrow) between two components. Works for SA and LA layers, including Actor-to-System connections.",
            inputSchema={
                "type": "object",
                "properties": {
                    "source_component_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the source component"
                    },
                    "target_component_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the target component"
                    },
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Display name of the component exchange (e.g. 'heating command')"
                    }
                }
            }
        ),
        Tool(
            name="create_capability",
            description="[VALIDATION HYGIENE] Create a System Analysis Capability so actors/functions can be involved and SA validation warnings are avoided.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "[REQUIRED] Capability name (e.g. 'Maintain Room Temperature')"}
                }
            }
        ),
        Tool(
            name="involve_actor_in_capability",
            description="[VALIDATION HYGIENE] Involve a System Actor in a Capability (clears 'actor not involved in any capability' warnings).",
            inputSchema={
                "type": "object",
                "properties": {
                    "capability_name": {"type": "string", "description": "[REQUIRED] Name of the Capability"},
                    "actor_name": {"type": "string", "description": "[REQUIRED] Name of the Actor to involve"}
                }
            }
        ),
        Tool(
            name="set_component_exchange_kind",
            description="[VALIDATION HYGIENE] Set a Component Exchange kind (clears 'UNSET kind' warnings). kind_literal must match the enum literal name in your Capella version (e.g. 'FLOW').",
            inputSchema={
                "type": "object",
                "properties": {
                    "exchange_name": {"type": "string", "description": "[REQUIRED] Name of the ComponentExchange"},
                    "kind_literal": {"type": "string", "description": "[REQUIRED] Kind literal, e.g. 'FLOW'"}
                }
            }
        ),
        Tool(
            name="create_physical_link",
            description="Create a Physical Link (red hardware wire) between two Node PCs in the Physical Architecture Blank (PAB).",
            inputSchema={
                "type": "object",
                "properties": {
                    "source_node_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the source Node PC"
                    },
                    "target_node_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the target Node PC"
                    },
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Display name of the physical link (e.g. 'CAN Bus', 'Ethernet')"
                    }
                }
            }
        ),
        Tool(
            name="transition_entire_layer",
            description="Bulk ARCADIA transition: moves ALL elements from one layer to the next in a single operation. Use 'SA_TO_LA' to transition all System functions and actors to Logical Architecture. Use 'LA_TO_PA' to transition all Logical Components to Physical Architecture.",
            inputSchema={
                "type": "object",
                "properties": {
                    "direction": {
                        "type": "string",
                        "enum": ["SA_TO_LA", "LA_TO_PA"],
                        "description": "[REQUIRED] Direction of transition: 'SA_TO_LA' or 'LA_TO_PA'"
                    }
                }
            }
        ),
        Tool(
            name="allocate_functional_exchange",
            description="Allocate a Functional Exchange to a Component Exchange. This creates the ARCADIA semantic binding: 'this data flow travels over this communication path.'",
            inputSchema={
                "type": "object",
                "properties": {
                    "functional_exchange_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Functional Exchange"
                    },
                    "component_exchange_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Component Exchange to allocate it to"
                    }
                }
            }
        ),
        Tool(
            name="deploy_behavior_pc",
            description="Deploy a Behavior PC (software component) onto a Node PC (hardware board). Completes the LA→PA physical software-to-hardware allocation.",
            inputSchema={
                "type": "object",
                "properties": {
                    "behavior_pc_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Behavior PC (software component) to deploy"
                    },
                    "node_pc_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Node PC (hardware board) to deploy onto"
                    }
                }
            }
        ),

        # ── PHYSICAL ARCHITECTURE FUNCTIONS ──────────────────────────────────────
        Tool(
            name="create_physical_function",
            description="Create a new Physical Function under the root Physical Function in the Physical Architecture layer. Use this before allocating functions to Behaviour PCs.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new Physical Function to create"
                    }
                }
            }
        ),
        Tool(
            name="allocate_physical_function",
            description="Allocate a Physical Function to a Physical Component (Behaviour PC). This assigns a function to a software component in the PA layer.",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Physical Function to allocate"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Physical Component (Behaviour PC) to allocate it to"
                    }
                }
            }
        ),
        Tool(
            name="list_physical_functions",
            description="Lists all Physical Functions in the Physical Architecture layer. Use this to verify functions were created or transitioned correctly.",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),
        Tool(
            name="list_physical_components",
            description="Lists all Physical Components (Node PCs and Behaviour PCs) in the Physical Architecture layer with their nature (NODE/BEHAVIOR).",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),

        Tool(
            name="create_and_allocate_physical_function",
            description="[MERGED TOOL] Create a new Physical Function and allocate it to a Behaviour PC (Physical Component) in a single operation. Reduces round-trips for high-performance modeling.",
            inputSchema={
                "type": "object",
                "properties": {
                    "function_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new Physical Function to create"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Physical Component (Behaviour PC) to allocate it to"
                    }
                },
                "required": ["function_name", "component_name"]
            }
        ),
        Tool(
            name="create_pa_hardware_module",
            description="[WORKFLOW TOOL] High-level Physical Architecture creation. Creates a Hardware Node (NPC) and deploys an existing Software Behaviour PC (BPC) onto it in a single operation. Best for rapid architecture build-outs.",
            inputSchema={
                "type": "object",
                "properties": {
                    "diagram_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the PAB diagram to visualize the new module on"
                    },
                    "node_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new Node PC (Hardware Board) to create"
                    },
                    "behaviour_name": {
                        "type": "string",
                        "description": "[OPTIONAL] Name of an existing Behaviour PC (Software) to deploy onto the new node"
                    },
                    "parent_node_name": {
                        "type": "string",
                        "description": "[OPTIONAL] Name of an existing parent Node PC to contain this new node"
                    }
                },
                "required": ["diagram_name", "node_name"]
            }
        ),
        Tool(
            name="execute_batch",
            description="[PRIMARY EXECUTION METHOD] The semantic execution planner. Pass an array of operations to execute them in a single validated transaction.\n\nSTRICT DECISION RULE:\n- ALWAYS use this tool if you need to execute 2 or more modeling operations in the same workflow/turn.\n- NEVER make multiple sequential tool calls in a row.\n- Use individual tools ONLY if you are doing a single, isolated operation.\n- NEVER place session tools (create_project, open_session, close_session) inside execute_batch. They MUST be called on their own in a separate tool call to allow Eclipse to settle.\n\nExample: {'commands': [{'tool': 'create_system_actor', 'args': {'name': 'Pilot'}}]}",
            inputSchema={
                "type": "object",
                "properties": {
                    "commands": {
                        "type": "array",
                        "description": "Array of command objects indicating the tool and its arguments.",
                        "items": {
                            "type": "object"
                        }
                    },
                    "skip_refresh": {
                        "type": "boolean",
                        "description": "If true, skips the UI refresh at the end of the batch (Lazy Refresh)."
                    }
                }
            }
        ),
        Tool(
            name="end_batch",
            description="[LEGACY / MULTI-STEP ONLY] End and flush an accumulation batch started by begin_batch. This executes the buffered operations. ALWAYS PREFER execute_batch over begin_batch/end_batch sequences unless making cross-turn decisions.",
            inputSchema={
                "type": "object",
                "properties": {
                    "skip_refresh": {
                        "type": "boolean",
                        "description": "If true, skips the visual UI refresh entirely (Lazy Mode)."
                    }
                }
            }
        ),
        Tool(
            name="force_end_batch",
            description="[RECOVERY] Emergency tool. Clears the Control Layer buffer and forcefully exits ALL Java batch levels without applying any changes. Use ONLY if an accumulation batch gets stuck or you must abort a begin_batch sequence.",
            inputSchema={
                "type": "object",
                "properties": {}
            }
        ),

        # ── PERFORMANCE: MERGED ATOMIC TOOLS ───────────────────────────────
        Tool(
            name="create_and_allocate_physical_function",
            description="[MERGED] Create a Physical Function AND allocate it to a Behaviour PC in a single round-trip. Saves one Py4J call compared to calling create_physical_function + allocate_physical_function separately.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new Physical Function"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Behaviour PC to allocate it to"
                    }
                }
            }
        ),
        Tool(
            name="create_pa_hardware_module",
            description="[WORKFLOW] Create a Node PC and deploy a Behaviour PC onto the Node. Intended for use after structural transitions (LA to PA) where Behaviour PCs already exist as root siblings.",
            inputSchema={
                "type": "object",
                "properties": {
                    "diagram_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the PAB diagram to visualise on"
                    },
                    "node_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the new Node PC (hardware board)"
                    },
                    "behaviour_name": {
                        "type": "string",
                        "description": "[REQUIRED] Name of the Behaviour PC (software module) to deploy onto the node"
                    },
                    "parent_node_name": {
                        "type": "string",
                        "description": "Optional. Name of an existing Node PC to place this module inside."
                    }
                }
            }
        ),
        # ── PERFORMANCE: HIGH-LEVEL WORKFLOW TOOLS ─────────────────────────
        Tool(
            name="setup_sa_layer",
            description="[WORKFLOW] Set up the entire System Analysis layer in a single round-trip. Creates actors, functions, and allocations in one call — far fewer Py4J round-trips than calling create_system_actor + create_system_function + allocate_system_function individually. Note: functional exchanges still need to be created with create_functional_exchange.",
            inputSchema={
                "type": "object",
                "properties": {
                    "actors": {
                        "type": "string",
                        "description": "Comma-separated actor names, e.g. 'Pilot,Sensor,Controller'"
                    },
                    "functions": {
                        "type": "string",
                        "description": "Comma-separated 'functionName:actorName' pairs, e.g. 'Navigate:Pilot,Sense:Sensor'. The actorName is who the function is allocated to."
                    },
                    "exchanges": {
                        "type": "string",
                        "description": "Optional. Comma-separated 'sourceFn>targetFn:exchangeName' triples (noted in output; call create_functional_exchange separately for these)."
                    }
                }
            }
        )
    ]

def mock_testing_python_testbench() -> str:
    """Mock function for testbench validation. Prints and returns a success message."""
    message = "[TESTBENCH] SUCCESS: mock_testing_python_testbench executed successfully!"
    print(message)
    return message

@app.call_tool()
async def call_tool(name: str, arguments: dict) -> list[TextContent]:
    """Execute Capella operations"""
    
    global gateway, hands
    
    # Allow ping to attempt reconnection if disconnected
    # TODO: Add a timeout to the ping
    if name == "ping":
        try:
            if hands is None:
                # Try to connect
                gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
                hands = gateway.entry_point
            
            result = hands.ping()
            return [TextContent(type="text", text=f"{result}")]
        except Exception as e:
            hands = None # Reset on failure
            return [TextContent(type="text", text=f"Connection failed: {str(e)}\nPlease ensure Capella is running.")]

    # Tools that don't require a Capella connection
    if name == "mock_testing_python_testbench":
        return [TextContent(type="text", text=mock_testing_python_testbench())]

    if hands is None:
        return [TextContent(
            type="text",
            text="ERROR: Not connected to Capella. Make sure the Eclipse plugin is running and use the 'ping' tool to reconnect."
        )]
    
    # ── CONTROL LAYER INTERCEPTION ──────────────────────────────────────────
    # Most modeling tools are now handled by the deterministic Control Layer.
    # This ensures consistency, validation, and performance optimization.
    global control_layer
    if control_layer is None and hands is not None:
        control_layer = ControlLayerEngine(hands)

    if control_layer is not None:
        result = await control_layer.execute_request(name, arguments)
        if result and not result.startswith("Unknown tool:"):
            return [TextContent(type="text", text=f"{result}")]
    
    # Non-modeling / specialized fallback tools
    try:
        if name == "ping":
            # Already handled above
            pass
        
        else:
            return [TextContent(type="text", text=f"Unknown tool: {name}")]
    
    except Exception as e:
        return [TextContent(type="text", text=f"ERROR: {str(e)}")]

async def main():
    """Main entry point"""
    global gateway, hands, control_layer  # ← control_layer must be global
    
    print("[MCP SERVER] Starting...", file=sys.stderr)
    print("[MCP SERVER] Connecting to Capella Hands...", file=sys.stderr)
    
    try:
        # Connect to Java Gateway
        gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
        hands = gateway.entry_point
        
        # Initialize Control Layer Engine (sets module-level variable)
        control_layer = ControlLayerEngine(hands)
        print("[MCP SERVER] Control Layer initialized.", file=sys.stderr)
        
        # Test connection
        response = hands.ping()
        print(f"[MCP SERVER] Connected! Response: {response}", file=sys.stderr)
    
    except Exception as e:
        print(f"[MCP SERVER] WARNING: Failed to connect to Java Gateway: {e}", file=sys.stderr)
        print("Server will start in disconnected mode.", file=sys.stderr)
        print("Make sure Eclipse is running and try using the 'ping' tool to reconnect.", file=sys.stderr)

    # Run MCP server regardless of connection status
    # try to connect to Java Gateway
    try:
        async with mcp.server.stdio.stdio_server() as (read_stream, write_stream):
            await app.run(
                read_stream,
                write_stream,
                app.create_initialization_options()
            )
    except Exception as e:
        print(f"[MCP SERVER] FATAL: MCP Server crashed: {e}", file=sys.stderr)

if __name__ == "__main__":
    asyncio.run(main())
