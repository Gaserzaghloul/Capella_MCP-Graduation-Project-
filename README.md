# Capella Model Context Protocol (MCP)

[![Sponsored by Siemens](https://img.shields.io/badge/Sponsored_by-Siemens-009999?style=for-the-badge&logo=siemens)](https://www.siemens.com)
[![Eclipse Capella](https://img.shields.io/badge/Capella-6.0.0-blue?style=for-the-badge)](https://eclipse.dev/capella/)
[![Python](https://img.shields.io/badge/Python-3.10+-yellow?style=for-the-badge&logo=python)](https://www.python.org/)
[![MCP](https://img.shields.io/badge/MCP-Ready-brightgreen?style=for-the-badge)](https://modelcontextprotocol.io/)


> [!IMPORTANT]
> #  Official Project Website
>
> ###  https://capella-mcp-copilot-gp.web.app/#team
>
> Explore the project architecture, documentation, demonstrations, implementation details, and meet the engineering team behind Capella MCP.

---

## Executive Summary

The Capella Model Context Protocol (MCP) is a next-generation, end-to-end automation platform designed for Model-Based Systems Engineering (MBSE). Functioning as an AI-native bridge, this system connects Large Language Models (LLMs) directly to the Eclipse Capella MBSE environment via a structured Model Context Protocol interface. 

This platform redefines how systems engineering is approached, eliminating the friction between abstract AI reasoning and formal, methodology-driven engineering tools. With Capella MCP, intelligent agents autonomously construct, validate, and dynamically visualize complex architectural models based on natural language instructions—all while operating under the strict, mathematically sound rules of the ARCADIA methodology.

---

## Prerequisites

Before deploying the platform, ensure the following dependencies are available depending on your target environment:
- **Python 3.10+** (For the Orchestration Layer)
- **Docker & Docker Compose** (For headless, containerized deployments)
- **Eclipse Capella 6.0.0+** (For local workstation execution)
- **Claude Desktop App** (Or any MCP-compatible AI client)

---

## Getting Started (Quick Start)

### 1. Docker Automated Setup (Recommended)
Built for enterprise automation pipelines, the platform offers a fully automated setup via Docker.

```bash
# 1. Clone the repository
git clone https://github.com/siemens/capella-mcp.git
cd capella-mcp

# 2. Build the Docker images
docker build -t capella-mcp-java -f Dockerfile.java .
docker build -t capella-mcp-python -f Dockerfile.python .

# 3. Run the integrated container
docker run -d --name capella-mcp-engine capella-mcp-python
```

### 2. Claude Desktop Configuration
To connect Claude to the Capella MCP server, append the following to your `claude_desktop_config.json` file (typically located at `~/Library/Application Support/Claude/claude_desktop_config.json` on macOS):

```json
{
  "mcpServers": {
    "capella-mcp": {
      "command": "docker",
      "args": [
        "exec",
        "-i",
        "capella-mcp-engine",
        "python3",
        "/app/python-brain/mcp_server.py"
      ]
    }
  }
}
```

---

## Sample Workflow: AI-Driven MBSE in Action

Once connected, you can interact with Capella natively through your AI client. Here is a demonstration of how abstract reasoning translates to formal engineering:

**User Prompt:**  
> *"Create a new System Actor named 'Driver' and assign the function 'Accelerate Vehicle' to it."*

**Under the Hood Execution:**
1. **Validation**: The Python Brain verifies the ARCADIA constraints (ensuring we are working within the System Analysis layer).
2. **State Check**: The system polls `get_model_elements` to ensure the "Driver" actor doesn't already exist.
3. **Batch Execution**: The Python Engine batches distinct commands and sends them over the Py4J socket:
   - `create_system_actor("Driver")`
   - `create_system_function("Accelerate Vehicle")`
   - `allocate_system_function("Accelerate Vehicle", "Driver")`
4. **Visual Realization**: The Java plugin executes the EMF manipulations. Finally, the agent calls `refresh_diagram` to visually render the new architecture without disrupting any existing manual diagram layouts.

---

## Project Structure

The project is structured into two highly cohesive layers, cleanly separating AI reasoning from deep Eclipse framework integration:

```text
Capella_MCP/
├── python-brain/          # MCP Server, execution routing, and AI validation rules
│   ├── mcp_server.py      # Primary MCP protocol endpoint
│   ├── control_layer/     # State-aware session engine
│   └── tests/             # Python-side unit testing
├── capella-hands/         # Java OSGi plugin source code
│   └── src/...            # Eclipse EMF execution delegators
├── docker/                # Container orchestration files
├── pom.xml                # Maven/Tycho build configuration for the Java plugin
└── MODERN_CAPELLA...      # Detailed MBSE engineering standards
```

---

## System Architecture & Design

### 1. The Python Brain (Orchestration & Control Plane)
Operating as the primary control plane, the Python module interprets, routes, and validates AI instructions before they ever reach the modeling environment.
- **MCP Server**: Acts as the standardized protocol endpoint, exposing a granular, structured toolset directly to the LLM agent.
- **State-Aware Engine**: Provides session continuity. It tracks real-time model states across successive tool invocations to maintain context and ensure structural integrity.
- **Rules Enforcement**: The gatekeeper for architectural correctness. It strictly enforces ARCADIA methodology invariants.
- **Execution Routing**: Translates and routes validated MCP tool requests to their corresponding Java counterparts via a high-speed Py4J socket connection.

### 2. The Java Capella Hands (Execution & Realization Layer)
A bespoke Java OSGi plugin embedded directly within the Eclipse Capella runtime. It acts as the "hands" of the system, translating Python instructions into concrete Eclipse Modeling Framework (EMF) object manipulations. Dedicated delegators handle highly specific engineering domains:
- **System Analysis (SA) & Logical Architecture (LA)**: Orchestrates actors, functions, and components.
- **Physical Architecture (PA)**: Drives hardware and behavior deployment.
- **Diagram Generation**: Coordinates the non-destructive "Smart Sync" drawing engine. It dynamically renders and updates SAB, LAB, and PAB diagrams without disrupting user-defined visual layouts.

---

## High-Performance Engineering

The platform is meticulously optimized to process high-frequency AI interactions with minimal latency, ensuring an instantaneous, end-to-end modeling experience:
- **Transactional Batch Execution**: Highly complex, multi-step modeling sequences can be buffered in the Python layer and committed as a single, atomic Py4J transaction.
- **JVM Warm-up Sequences**: Upon initialization, the system executes synthetic payloads to pre-compile execution paths in the Java Just-In-Time (JIT) compiler, completely eliminating cold-start delays.
- **Strict Idempotency**: The execution layer requires the current architectural state to be polled and verified prior to any write operations, ensuring pristine EMF models.

---

## Adherence to Modeling Standards

Capella MCP operates in strict compliance with the ARCADIA methodology:
- **Unidirectional Layer Isolation**: Enforces progressive modeling from System Analysis down to Physical Architecture.
- **Topological Integrity**: Demands a sequential, logical construction order (Actors -> Functions -> Allocations).
- **Semantic-Visual Decoupling**: The underlying EMF model structure is completely abstracted from visual rendering. The agent must explicitly trigger the diagram engine to realize changes graphically.

---

## Troubleshooting & FAQ

**Q: The AI agent complains that it cannot connect to Capella.**  
**A:** This typically means the Py4J socket (Port `25333`) is blocked, or the Java plugin is not running. If using Docker, ensure the `capella-mcp-engine` container is running (`docker ps`). If running locally, verify that Eclipse Capella is open and the OSGi plugin has successfully started in the Equinox console.

**Q: The AI created elements, but I don't see them on the diagram!**  
**A:** This is intentional. Due to the Semantic-Visual decoupling, elements are created in the underlying EMF database first. The AI must explicitly call the `refresh_diagram` tool to draw them. You can ask the AI to "refresh the diagram" to see your changes.

**Q: Docker build fails while downloading Eclipse dependencies.**  
**A:** Maven/Tycho requires a stable internet connection to resolve P2 repositories. If you are behind a corporate firewall, ensure your Docker daemon is configured with the appropriate HTTP/HTTPS proxy settings.

---

## Developer Guide & Building from Source

To compile the Java Capella plugin for local workstation execution:
1. Ensure Apache Maven is installed.
2. Navigate to the project root.
3. Build using Tycho:
   ```bash
   mvn clean verify
   ```
This will compile the OSGi bundles and package them for deployment into a local Eclipse Capella 6.0.0 instance.

---

## Acknowledgments

Capella MCP was developed as a collaborative graduation project by our engineering team. We extend our sincere gratitude to **Siemens** for their generous sponsorship, technical guidance, and support in bringing this automation platform to life.

---

## License

This project is licensed under the MIT License - see the `LICENSE` file for details.
