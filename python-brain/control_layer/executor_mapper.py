"""
Central mapping of tool names to Java method names and their expected argument keys.
Maintaining this here ensures the Executor remains clean and deterministic.
"""

TOOL_TO_JAVA_METHOD = {
    # Session Management
    "ping": ("ping", []),
    "create_project": ("createCapellaProject", ["name"]),
    "open_session": ("openSession", ["name"]),
    "close_session": ("closeSession", ["name"]),
    "list_sessions": ("listOpenSessions", []),
    "get_model_info": ("getModelInfo", []),
    "get_model_elements": ("getModelElements", []),
    "refresh_diagrams": ("refreshOpenDiagrams", []),
    
    # SA Layer
    "create_system_actor": ("createSystemActor", ["name"]),
    "create_system_function": ("createSystemFunction", ["name"]),
    "allocate_system_function": ("allocateSystemFunctionToSystemComponent", ["function_name", "component_name"]),
    "create_sab_diagram": ("createSabDiagram", ["name", "target_component_names"]),
    "create_capability": ("createCapability", ["name"]),
    "involve_actor_in_capability": ("involveActorInCapability", ["capability_name", "actor_name"]),
    "create_mission": ("createMission", ["name", "capabilityName"]),
    "create_scenario": ("createScenario", ["capabilityName", "scenarioName"]),
    
    # LA Layer
    "create_logical_component": ("createLogicalComponent", ["name"]),
    "list_logical_functions": ("listLogicalFunctions", []),
    "list_physical_functions": ("listPhysicalFunctions", []),
    "list_physical_components": ("listPhysicalComponents", []),
    "allocate_logical_function": ("allocateLogicalFunctionToLogicalComponent", ["function_name", "component_name"]),
    "create_lab_diagram": ("createLabDiagram", ["name", "target_component_names"]),
    "transition_system_function": ("transitionSystemFunctionToLogical", ["name"]),
    "transition_system_actor": ("transitionSystemActorToLogical", ["name"]),
    
    # PA Layer
    "create_physical_component": ("createPhysicalComponent", ["name"]),
    "create_physical_actor": ("createPhysicalActor", ["name", "logical_actor_name", "diagram_name"]),
    "create_node_pc": ("createNodePC", ["diagram_name", "parent_node_name", "name"]),
    "create_behaviour_node_pc": ("createBehaviourNodePC", ["diagram_name", "parent_node_name", "name"]),
    "deploy_behavior_pc": ("deployBehaviorPcToNodePc", ["behavior_pc_name", "node_pc_name"]),
    "create_physical_function": ("createPhysicalFunction", ["name"]),
    "allocate_physical_function": ("allocatePhysicalFunction", ["function_name", "component_name"]),
    "create_pab_diagram": ("createPabDiagram", ["name", "target_node_names"]),
    "create_physical_link": ("createPhysicalLink", ["source_node_name", "target_node_name", "name"]),
    "create_and_allocate_physical_function": ("createAndAllocatePhysicalFunction", ["function_name", "component_name"]),
    "create_pa_hardware_module": ("createPaHardwareModule", ["diagram_name", "node_name", "behaviour_name", "parent_node_name"]),
    "realize_logical_component": ("realizeLogicalComponent", ["physical_component_name", "logical_component_name"]),
    
    # Cross cutting
    "create_functional_exchange": ("createFunctionalExchange", ["source_function_name", "target_function_name", "name"]),
    "create_component_exchange": ("createComponentExchange", ["source_component_name", "target_component_name", "name"]),
    "set_component_exchange_kind": ("setComponentExchangeKind", ["exchange_name", "kind_literal"]),
    "transition_entire_layer": ("transitionEntireLayer", ["direction"]),
    "allocate_functional_exchange": ("allocateFunctionalExchangeToComponentExchange", ["functional_exchange_name", "component_exchange_name"]),
    "transition_logical_actor_to_physical": ("transitionLogicalActorToPhysical", ["name"]),
    "refresh_diagram": ("refreshDiagram", ["name"]),
    "validate_model": ("validateModel", ["layer"]),

    # Security-Scoped Model Cleanup
    "delete_orphaned_element": ("deleteOrphanedElement", ["element_name"]),
    "mark_as_deprecated":      ("markAsDeprecated",      ["element_name"]),

    # NOTE: begin_batch, end_batch, force_end_batch are intercepted by the
    # ControlLayerEngine BEFORE reaching the Executor. No Java mapping needed.
}
