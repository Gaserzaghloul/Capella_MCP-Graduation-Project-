import sys
from py4j.java_gateway import JavaGateway, GatewayParameters

def run_interactive_session():
    print("🧠 [PYTHON] Connecting to Capella Hands...")
    try:
        gateway = JavaGateway(gateway_parameters=GatewayParameters(port=25333))
        hands = gateway.entry_point
        
        # Verify connection
        print(f"   Status: {hands.ping()}")
        while True:
            print("\n" + "="*40)
            print("🚀 Capella Session Manager")
            print("="*40)
            print("Current Status:")
            print(hands.getModelInfo())
            print("-" * 40)
            print("Options:")
            print("  [name]      -> Open existing project (e.g., 'Library')")
            print("  new:[name]  -> Create NEW project (e.g., 'new:MyProject')")
            print("  lab:[name]  -> Create NEW LAB Diagram (e.g., 'lab:MyDiagram')")
            print("  q           -> Quit")
            print("-" * 40)
            
            user_input = input("Enter command: ").strip()
            
            if user_input.lower() == 'q':
                break
                
            if not user_input:
                continue
            
            if user_input.lower().startswith("new:"):
                # Creation Mode
                project_name = user_input[4:].strip()
                if not project_name:
                    print("❌ Error: Please specify a name (e.g., new:MyModel)")
                    continue
                    
                print(f"\n🏗️ Attempting to CREATE project '{project_name}'...")
                result = hands.createCapellaProject(project_name)
                print(f"Result: {result}")
            
            elif user_input.lower().startswith("lab:"):
                # Diagram Creation Mode
                diagram_name = user_input[4:].strip()
                if not diagram_name:
                     print("❌ Error: Please specify a diagram name (e.g., lab:MySystem)")
                     continue

                print(f"\n📊 Attempting to CREATE LAB diagram '{diagram_name}'...")
                result = hands.createLogicalArchitectureBlank(diagram_name)
                print(f"Result: {result}")

            else:
                # Open Mode
                project_name = user_input
                print(f"\n🔄 Attempting to OPEN '{project_name}'...")
                result = hands.openSession(project_name)
                print(f"Result: {result}")
            
    except Exception as e:
        print(f"\n❌ Connection failed: {e}")
        print("Ensure the Eclipse Runtime Workbench is running!")

if __name__ == "__main__":
    run_interactive_session()
