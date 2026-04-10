import sys
import asyncio

# Force UTF-8 (just in case)
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.stderr.reconfigure(encoding="utf-8", errors="replace")

# Mock the Java Gateway for this test
class MockHands:
    def executeBatchCalls(self, commands, args, skipRefresh):
        print(f"    [Mock Java] executeBatchCalls called with {len(commands)} commands. skipRefresh={skipRefresh}")
        for i, cmd in enumerate(commands):
            print(f"      - {cmd}({args[i]})")
        return "SUCCESS"
    
    def forceEndBatch(self):
        return "SUCCESS"

class MockGateway:
    def __init__(self):
        self.entry_point = MockHands()

sys.path.append(r"C:\Users\ELMADENA\Desktop\Graduation_repo\MCP\AE\starting_work_to_test_arch\python-brain")

from control_layer.engine import ControlLayerEngine

async def main():
    print("Initializing engine...")
    gateway = MockGateway()
    engine = ControlLayerEngine(gateway.entry_point)
    
    print("\n--- Test 1: Direct execute_batch ---")
    res = await engine.execute_request("execute_batch", {
        "commands": [
            {"tool": "create_logical_component", "args": {"name": "TestLC"}},
            {"tool": "create_physical_component", "args": {"name": "TestPC"}}
        ]
    })
    print(f"Result: {res}")
    
    print("\n--- Test 2: Accumulation mode (begin_batch/end_batch) ---")
    res1 = await engine.execute_request("begin_batch", {})
    print(f"begin_batch res: {res1}")
    
    res2 = await engine.execute_request("create_logical_component", {"name": "AccLC"})
    print(f"createLC res: {res2}")
    
    res3 = await engine.execute_request("create_physical_component", {"name": "AccPC"})
    print(f"createPC res: {res3}")
    
    res4 = await engine.execute_request("end_batch", {"skip_refresh": True})
    print(f"end_batch res: {res4}")

if __name__ == "__main__":
    asyncio.run(main())
