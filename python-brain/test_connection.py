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
        
        print("\n[PYTHON] Connection Successful!")
        return True
        
    except Exception as e:
        print(f"\n[PYTHON] Connection Failed: {e}")
        return False

if __name__ == "__main__":
    test_connection()
