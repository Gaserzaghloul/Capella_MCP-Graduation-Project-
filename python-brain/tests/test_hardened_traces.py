import sys
import os
import asyncio
from unittest.mock import MagicMock

# Add project root to path
sys.path.append(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from control_layer.engine import ControlLayerEngine

async def run_trace_examples():
    """
    Demonstrates the hardened Control Layer's deterministic traces for various scenarios.
    """
    mock_hands = MagicMock()
    # Mock some basic success responses
    mock_hands.createSystemActor.return_value = "SUCCESS: Created Pilot"
    mock_hands.executeBatchCalls.return_value = "SUCCESS: Batch executed (2 ops)"
    mock_hands.setupSaLayer.return_value = "SUCCESS: SA Layer Setup"
    
    engine = ControlLayerEngine(mock_hands)

    print("\n" + "="*50)
    print("🎯 CAPELLA CONTROL LAYER: HARDENED TRACE DEMO")
    print("="*50)

    # SCENARIO 1: Simple Atomic Request
    print("\n>>> SCENARIO 1: Simple Atomic Request")
    res1 = await engine.execute_request("create_system_actor", {"name": "Pilot"})
    print(f"Result: {res1}")

    # SCENARIO 2: Multi-step Batch (Same Layer)
    print("\n>>> SCENARIO 2: Multi-step Batch (Same Layer: SA)")
    commands = [
        {"tool": "create_system_actor", "args": {"name": "Sensor"}},
        {"tool": "create_system_function", "args": {"name": "SenseData"}}
    ]
    res2 = await engine.execute_request("execute_batch", {"commands": commands})
    print(f"Result: {res2}")

    # SCENARIO 3: High-Level Workflow
    print("\n>>> SCENARIO 3: High-Level Workflow")
    # Even if called directly, it's identified as WORKFLOW
    res3 = await engine.execute_request("setup_sa_layer", {"actors": "A,B", "functions": "fn:A"})
    print(f"Result: {res3}")

    # SCENARIO 4: Cross-Layer Violation (Blocked)
    print("\n>>> SCENARIO 4: Cross-Layer Violation (Blocked)")
    bad_commands = [
        {"tool": "create_system_actor", "args": {"name": "User"}}, # SA
        {"tool": "create_physical_component", "args": {"name": "HardDrive"}} # PA
    ]
    res4 = await engine.execute_request("execute_batch", {"commands": bad_commands})
    print(f"Result: {res4}")

    # SCENARIO 5: Ordering Violation (Blocked)
    print("\n>>> SCENARIO 5: Ordering Violation (Blocked)")
    # Trying to allocate before creating in the same batch
    ordered_bad_commands = [
        {"tool": "allocate_system_function", "args": {"name": "NavEx", "function_name": "NewFn", "component_name": "C"}},
        {"tool": "create_system_function", "args": {"name": "NewFn"}}
    ]
    res5 = await engine.execute_request("execute_batch", {"commands": ordered_bad_commands})
    print(f"Result: {res5}")

if __name__ == "__main__":
    asyncio.run(run_trace_examples())
