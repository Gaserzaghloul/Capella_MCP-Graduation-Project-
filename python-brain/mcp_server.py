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

# Initialize MCP Server
app = Server("capella-mcp")

# Connect to Java Gateway (will be initialized in main)
gateway = None
hands = None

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
                        "description": "The name of the new project to create."
                    }
                },
                "required": ["name"]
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
                        "description": "The name of the project in the Capella Project Explorer (e.g., 'Library')"
                    }
                },
                "required": ["name"]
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
                        "description": "The name of the project to close in Capella."
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the logical component to create"
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the new physical component"
                    }
                },
                "required": ["name"]
            }
        ),
        Tool(
            name="create_physical_actor",
            description="Create a proper Physical Actor in PA, optionally realize a Logical Actor, and optionally place it on a PAB diagram.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string"},
                    "logical_actor_name": {"type": "string", "description": "Optional Logical Actor to realize"},
                    "diagram_name": {"type": "string", "description": "Optional PAB diagram name for visualization"}
                },
                "required": ["name"]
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
                    "name": {"type": "string", "description": "Name of the new diagram"},
                    "target_component_names": {"type": "string", "description": "Comma-separated names of Logical Components to show on the diagram (e.g. 'LogicalNavSystem, LogicControl')"}
                },
                "required": ["name"],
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
                        "description": "Name of the new PAB diagram"
                    },
                    "target_node_names": {
                        "type": "string",
                        "description": "Optional. Comma-separated names of Node PCs to show. If omitted, all nodes are shown."
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the PAB diagram to add the Node PC to"
                    },
                    "parent_node_name": {
                        "type": "string",
                        "description": "Optional. Name of the existing Node PC to place this new node inside. If empty, the node is created at the root level."
                    },
                    "name": {
                        "type": "string",
                        "description": "Name of the new Node PC"
                    }
                },
                "required": ["diagram_name", "name"]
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
                        "description": "Name of the PAB diagram to add the Behaviour Node PC to"
                    },
                    "parent_node_name": {
                        "type": "string",
                        "description": "Name of the existing parent Node PC to contain this behaviour node"
                    },
                    "name": {
                        "type": "string",
                        "description": "Name of the new Behaviour Node PC"
                    }
                },
                "required": ["diagram_name", "parent_node_name", "name"]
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
            name="ping",
            description="Test connection to Capella Hands Gateway",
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
                        "description": "Name of the system actor to create (e.g. 'User', 'Sensor')"
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the system function to create"
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the system function"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "Name of the system component to allocate it to"
                    }
                },
                "required": ["function_name", "component_name"]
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
                        "description": "Name of the new SAB diagram"
                    },
                    "target_component_names": {
                        "type": "string",
                        "description": "Optional. Comma-separated names of System Components to show (e.g. 'NavSystem, Control'). If omitted, all sub-components are shown."
                    }
                },
                "required": ["name"],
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
                        "description": "Name of the System Function to transition"
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the System Actor to transition"
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the Logical Actor to transition"
                    }
                },
                "required": ["name"]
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
                        "description": "Exact name of the diagram to refresh (e.g. 'Nav SAB')"
                    }
                },
                "required": ["name"]
            }
        ),
        Tool(
            name="list_logical_functions",
            description="Lists all Logical Functions in the Logical Architecture layer. Use this to verify that transition_system_function created logical functions successfully.",
            inputSchema={
                "type": "object",
                "properties": {},
                "required": []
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
                        "description": "Name of the Logical Function"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "Name of the Logical Component to allocate it to"
                    }
                },
                "required": ["function_name", "component_name"]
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
                        "description": "Name of the source function (where data comes FROM)"
                    },
                    "target_function_name": {
                        "type": "string",
                        "description": "Name of the target function (where data goes TO)"
                    },
                    "name": {
                        "type": "string",
                        "description": "Display name of the exchange (e.g. 'user target obj', 'heating command')"
                    }
                },
                "required": ["source_function_name", "target_function_name", "name"]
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
                        "description": "Name of the source component"
                    },
                    "target_component_name": {
                        "type": "string",
                        "description": "Name of the target component"
                    },
                    "name": {
                        "type": "string",
                        "description": "Display name of the component exchange (e.g. 'heating command')"
                    }
                },
                "required": ["source_component_name", "target_component_name", "name"]
            }
        ),
        Tool(
            name="create_capability",
            description="[VALIDATION HYGIENE] Create a System Analysis Capability so actors/functions can be involved and SA validation warnings are avoided.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {"type": "string", "description": "Capability name (e.g. 'Maintain Room Temperature')"}
                },
                "required": ["name"]
            }
        ),
        Tool(
            name="involve_actor_in_capability",
            description="[VALIDATION HYGIENE] Involve a System Actor in a Capability (clears 'actor not involved in any capability' warnings).",
            inputSchema={
                "type": "object",
                "properties": {
                    "capability_name": {"type": "string"},
                    "actor_name": {"type": "string"}
                },
                "required": ["capability_name", "actor_name"]
            }
        ),
        Tool(
            name="set_component_exchange_kind",
            description="[VALIDATION HYGIENE] Set a Component Exchange kind (clears 'UNSET kind' warnings). kind_literal must match the enum literal name in your Capella version (e.g. 'FLOW').",
            inputSchema={
                "type": "object",
                "properties": {
                    "exchange_name": {"type": "string"},
                    "kind_literal": {"type": "string"}
                },
                "required": ["exchange_name", "kind_literal"]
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
                        "description": "Name of the source Node PC"
                    },
                    "target_node_name": {
                        "type": "string",
                        "description": "Name of the target Node PC"
                    },
                    "name": {
                        "type": "string",
                        "description": "Display name of the physical link (e.g. 'CAN Bus', 'Ethernet')"
                    }
                },
                "required": ["source_node_name", "target_node_name", "name"]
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
                        "description": "Direction of transition: 'SA_TO_LA' or 'LA_TO_PA'"
                    }
                },
                "required": ["direction"]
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
                        "description": "Name of the Functional Exchange"
                    },
                    "component_exchange_name": {
                        "type": "string",
                        "description": "Name of the Component Exchange to allocate it to"
                    }
                },
                "required": ["functional_exchange_name", "component_exchange_name"]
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
                        "description": "Name of the Behavior PC (software component) to deploy"
                    },
                    "node_pc_name": {
                        "type": "string",
                        "description": "Name of the Node PC (hardware board) to deploy onto"
                    }
                },
                "required": ["behavior_pc_name", "node_pc_name"]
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
                        "description": "Name of the new Physical Function to create"
                    }
                },
                "required": ["name"]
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
                        "description": "Name of the Physical Function to allocate"
                    },
                    "component_name": {
                        "type": "string",
                        "description": "Name of the Physical Component (Behaviour PC) to allocate it to"
                    }
                },
                "required": ["function_name", "component_name"]
            }
        ),
        Tool(
            name="list_physical_functions",
            description="Lists all Physical Functions in the Physical Architecture layer. Use this to verify functions were created or transitioned correctly.",
            inputSchema={
                "type": "object",
                "properties": {},
                "required": []
            }
        ),
        Tool(
            name="list_physical_components",
            description="Lists all Physical Components (Node PCs and Behaviour PCs) in the Physical Architecture layer with their nature (NODE/BEHAVIOR).",
            inputSchema={
                "type": "object",
                "properties": {},
                "required": []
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
    
    try:
        if name == "ping":
            # Already handled above
            pass
        
        elif name == "create_logical_component":
            component_name = arguments.get("name")
            result = hands.createLogicalComponent(component_name)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "create_physical_component":
            component_name = arguments.get("name")
            result = hands.createPhysicalComponent(component_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_physical_actor":
            actor_name = arguments.get("name")
            logical_actor_name = arguments.get("logical_actor_name", "")
            diagram_name = arguments.get("diagram_name", "")
            result = hands.createPhysicalActor(actor_name, logical_actor_name, diagram_name)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "open_session":
            project_name = arguments.get("name")
            result = hands.openSession(project_name)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "close_session":
            project_name = arguments.get("name")
            result = hands.closeSession(project_name)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "list_sessions":
            result = hands.listOpenSessions()
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "create_project":
            project_name = arguments.get("name")
            result = hands.createCapellaProject(project_name)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "refresh_diagrams":
            result = hands.refreshOpenDiagrams()
            return [TextContent(type="text", text=f"{result}")]
        
        elif name == "get_model_info":
            result = hands.getModelInfo()
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_lab_diagram":
            diagram_name = arguments.get("name")
            target_component_names = arguments.get("target_component_names", "")
            result = hands.createLabDiagram(diagram_name, target_component_names)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_pab_diagram":
            diagram_name = arguments.get("name")
            target_node_names = arguments.get("target_node_names", "")
            result = hands.createPabDiagram(diagram_name, target_node_names)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_node_pc":
            diagram_name = arguments.get("diagram_name")
            parent_node_name = arguments.get("parent_node_name", "") # Optional
            component_name = arguments.get("name")
            result = hands.createNodePC(diagram_name, parent_node_name, component_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_behaviour_node_pc":
            diagram_name = arguments.get("diagram_name")
            parent_node_name = arguments.get("parent_node_name")
            component_name = arguments.get("name")
            result = hands.createBehaviourNodePC(diagram_name, parent_node_name, component_name)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "create_system_actor":
            actor_name = arguments.get("name")
            result = hands.createSystemActor(actor_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_system_function":
            function_name = arguments.get("name")
            result = hands.createSystemFunction(function_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "allocate_system_function":
            function_name = arguments.get("function_name")
            component_name = arguments.get("component_name")
            result = hands.allocateSystemFunctionToSystemComponent(function_name, component_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_sab_diagram":
            diagram_name = arguments.get("name")
            target_component_names = arguments.get("target_component_names", "")
            result = hands.createSabDiagram(diagram_name, target_component_names)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "transition_system_function":
            function_name = arguments.get("name")
            result = hands.transitionSystemFunctionToLogical(function_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "transition_system_actor":
            actor_name = arguments.get("name")
            result = hands.transitionSystemActorToLogical(actor_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "transition_logical_actor_to_physical":
            actor_name = arguments.get("name")
            result = hands.transitionLogicalActorToPhysical(actor_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "refresh_diagram":
            diagram_name = arguments.get("name")
            result = hands.refreshDiagram(diagram_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "list_logical_functions":
            result = hands.listLogicalFunctions()
            return [TextContent(type="text", text=f"{result}")]

        elif name == "allocate_logical_function":
            function_name = arguments.get("function_name")
            component_name = arguments.get("component_name")
            result = hands.allocateLogicalFunctionToLogicalComponent(function_name, component_name)
            return [TextContent(type="text", text=f"{result}")]
        
        # ── PHASE 1: WIRING ──────────────────────────────────────────────────────
        elif name == "create_functional_exchange":
            source_fn = arguments.get("source_function_name")
            target_fn = arguments.get("target_function_name")
            exchange_name = arguments.get("name")
            result = hands.createFunctionalExchange(source_fn, target_fn, exchange_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_component_exchange":
            source_comp = arguments.get("source_component_name")
            target_comp = arguments.get("target_component_name")
            exchange_name = arguments.get("name")
            result = hands.createComponentExchange(source_comp, target_comp, exchange_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_capability":
            cap_name = arguments.get("name")
            result = hands.createCapability(cap_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "involve_actor_in_capability":
            cap_name = arguments.get("capability_name")
            actor_name = arguments.get("actor_name")
            result = hands.involveActorInCapability(cap_name, actor_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "set_component_exchange_kind":
            ex_name = arguments.get("exchange_name")
            kind_lit = arguments.get("kind_literal")
            result = hands.setComponentExchangeKind(ex_name, kind_lit)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_physical_link":
            source_node = arguments.get("source_node_name")
            target_node = arguments.get("target_node_name")
            link_name = arguments.get("name")
            result = hands.createPhysicalLink(source_node, target_node, link_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "transition_entire_layer":
            direction = arguments.get("direction")
            result = hands.transitionEntireLayer(direction)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "allocate_functional_exchange":
            fe_name = arguments.get("functional_exchange_name")
            ce_name = arguments.get("component_exchange_name")
            result = hands.allocateFunctionalExchangeToComponentExchange(fe_name, ce_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "deploy_behavior_pc":
            behavior_pc = arguments.get("behavior_pc_name")
            node_pc = arguments.get("node_pc_name")
            result = hands.deployBehaviorPcToNodePc(behavior_pc, node_pc)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "create_physical_function":
            function_name = arguments.get("name")
            result = hands.createPhysicalFunction(function_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "allocate_physical_function":
            function_name = arguments.get("function_name")
            component_name = arguments.get("component_name")
            result = hands.allocatePhysicalFunction(function_name, component_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "list_physical_functions":
            result = hands.listPhysicalFunctions()
            return [TextContent(type="text", text=f"{result}")]

        elif name == "list_physical_components":
            result = hands.listPhysicalComponents()
            return [TextContent(type="text", text=f"{result}")]

        else:
            return [TextContent(type="text", text=f"Unknown tool: {name}")]
    
    except Exception as e:
        return [TextContent(type="text", text=f"ERROR: {str(e)}")]

async def main():
    """Main entry point"""
    global gateway, hands
    
    print("[MCP SERVER] Starting...", file=sys.stderr)
    print("[MCP SERVER] Connecting to Capella Hands...", file=sys.stderr)
    
    try:
        # Connect to Java Gateway
        gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
        hands = gateway.entry_point
        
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
