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
            name="open_session",
            description="Open a specific Capella project (session) by name. Use this to switch between active models.",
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
            name="create_project",
            description="Create a new Capella project with default settings (System Engineering, Operational Analysis, Physical Architecture enabled).",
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
            description="Create a new Physical Architecture Blank (PAB) diagram in the active Capella project.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "Name of the new diagram"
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
            name="create_system_component",
            description="Create a new System Component in the active Capella model (SA layer)",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "Name of the system component to create"
                    }
                },
                "required": ["name"]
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
            description="Create a new System Architecture Blank (SAB) diagram and automatically populate it with a specific System Component and all its allocated functions.",
            inputSchema={
                "type": "object",
                "properties": {
                    "name": {
                        "type": "string",
                        "description": "Name of the new SAB diagram"
                    },
                    "target_component_name": {
                        "type": "string",
                        "description": "Name of the System Component to show on the diagram"
                    }
                },
                "required": ["name", "target_component_name"]
            }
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
            
        elif name == "open_session":
            project_name = arguments.get("name")
            result = hands.openSession(project_name)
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
            result = hands.createPhysicalArchitectureBlank(diagram_name)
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
            
        elif name == "create_system_component":
            component_name = arguments.get("name")
            result = hands.createSystemComponent(component_name)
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
            target_component_name = arguments.get("target_component_name")
            result = hands.createSabDiagram(diagram_name, target_component_name)
            return [TextContent(type="text", text=f"{result}")]
            
        elif name == "transition_system_function":
            function_name = arguments.get("name")
            result = hands.transitionSystemFunctionToLogical(function_name)
            return [TextContent(type="text", text=f"{result}")]

        elif name == "transition_system_actor":
            actor_name = arguments.get("name")
            result = hands.transitionSystemActorToLogical(actor_name)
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
