from py4j.java_gateway import JavaGateway, GatewayParameters
import sys

def test_connection():
    try:
        print("[PYTHON] Connecting to Capella Hands...")
        
        # Connect to the JVM
        gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
        hands = gateway.entry_point
        
        # Test 1: Ping
        print("\nTest 1: Ping")
        response = hands.ping()
        print(f"   Result: {response}")
        
        # Test 2: Model Info
        print("\nTest 2: Model Info")
        info = hands.getModelInfo()
        print(f"   Result: {info}")

        # Test 3: LAB Diagram
        print("\nTest 3: Create LAB Diagram")
        lab_result = hands.createLogicalArchitectureBlank("TestLAB_Diag")
        print(f"   Result: {lab_result}")

        # Test 4: PAB Diagram
        print("\nTest 4: Create PAB Diagram")
        pab_result = hands.createPhysicalArchitectureBlank("TestPAB_Diag")
        print(f"   Result: {pab_result}")
        
        print("\n[PYTHON] Connection and Tests Successful!")
        return True
        
    except Exception as e:
        print(f"\n[PYTHON] Connection Failed: {e}")
        return False

if __name__ == "__main__":
    test_connection()
