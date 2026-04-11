from enum import Enum
from typing import List, Dict, Any, Optional
from dataclasses import dataclass, field

# ──────────────────────────────────────────────────────────────────────────────
# ENUMS
# ──────────────────────────────────────────────────────────────────────────────

class ExecutionStrategy(Enum):
    WORKFLOW = "workflow"
    BATCH    = "batch"
    ATOMIC   = "atomic"

class ArchitectureLayer(Enum):
    SA          = "System Analysis"
    LA          = "Logical Architecture"
    PA          = "Physical Architecture"
    CROSS_LAYER = "Cross Layer"
    GENERAL     = "General"

class TransactionStatus(Enum):
    PENDING = "PENDING"
    SUCCESS = "SUCCESS"
    FAILED  = "FAILED"

# ──────────────────────────────────────────────────────────────────────────────
# EXECUTION PLAN (Immutable once created)
# ──────────────────────────────────────────────────────────────────────────────

@dataclass
class ExecutionPlan:
    """
    Formal, canonical, immutable execution contract.
    Same input → same ExecutionPlan (guaranteed by Analyzer normalization).
    """
    type:          ExecutionStrategy
    layer:         ArchitectureLayer
    operations:    List[Dict[str, Any]]   # normalized & sorted
    selected_tool: str
    skip_refresh:  bool = False

# ──────────────────────────────────────────────────────────────────────────────
# TOOL → LAYER MAP  (single source of truth)
# ──────────────────────────────────────────────────────────────────────────────

TOOL_LAYER_MAP: Dict[str, ArchitectureLayer] = {
    # SA Layer
    "create_system_actor":          ArchitectureLayer.SA,
    "create_system_function":       ArchitectureLayer.SA,
    "allocate_system_function":     ArchitectureLayer.SA,
    "create_sab_diagram":           ArchitectureLayer.SA,
    "create_capability":            ArchitectureLayer.SA,
    "involve_actor_in_capability":  ArchitectureLayer.SA,
    "setup_sa_layer":               ArchitectureLayer.SA,

    # LA Layer
    "create_logical_component":                 ArchitectureLayer.LA,
    "list_logical_functions":                   ArchitectureLayer.LA,
    "allocate_logical_function":                ArchitectureLayer.LA,
    "create_lab_diagram":                       ArchitectureLayer.LA,
    "transition_system_function":               ArchitectureLayer.LA,
    "transition_system_actor":                  ArchitectureLayer.LA,

    # PA Layer
    "create_physical_component":                ArchitectureLayer.PA,
    "create_physical_actor":                    ArchitectureLayer.PA,
    "create_node_pc":                           ArchitectureLayer.PA,
    "create_behaviour_node_pc":                 ArchitectureLayer.PA,
    "deploy_behavior_pc":                       ArchitectureLayer.PA,
    "create_physical_function":                 ArchitectureLayer.PA,
    "allocate_physical_function":               ArchitectureLayer.PA,
    "create_pab_diagram":                       ArchitectureLayer.PA,
    "create_physical_link":                     ArchitectureLayer.PA,
    "create_and_allocate_physical_function":    ArchitectureLayer.PA,
    "create_pa_hardware_module":                ArchitectureLayer.PA,

    # Cross-Cutting (linkage operations spanning multiple layers)
    "create_functional_exchange":               ArchitectureLayer.CROSS_LAYER,
    "create_component_exchange":                ArchitectureLayer.CROSS_LAYER,
    "set_component_exchange_kind":              ArchitectureLayer.CROSS_LAYER,
    "transition_entire_layer":                  ArchitectureLayer.CROSS_LAYER,
    "allocate_functional_exchange":             ArchitectureLayer.CROSS_LAYER,
    "transition_logical_actor_to_physical":     ArchitectureLayer.CROSS_LAYER,
    "refresh_diagram":                          ArchitectureLayer.CROSS_LAYER,

    # General / Session management
    "ping":             ArchitectureLayer.GENERAL,
    "create_project":   ArchitectureLayer.GENERAL,
    "open_session":     ArchitectureLayer.GENERAL,
    "close_session":    ArchitectureLayer.GENERAL,
    "list_sessions":    ArchitectureLayer.GENERAL,
    "get_model_info":   ArchitectureLayer.GENERAL,
    "refresh_diagrams": ArchitectureLayer.GENERAL,

    # Batch lifecycle (manual batch control)
    "begin_batch":     ArchitectureLayer.GENERAL,
    "end_batch":       ArchitectureLayer.GENERAL,
    "force_end_batch": ArchitectureLayer.GENERAL,
}

# ──────────────────────────────────────────────────────────────────────────────
# WORKFLOW MAP  (intent → high-level batched Java method)
# ──────────────────────────────────────────────────────────────────────────────

WORKFLOW_MAP: Dict[str, str] = {
    "BULK_SA_SETUP": "setup_sa_layer",
}

# ──────────────────────────────────────────────────────────────────────────────
# MULTI-STEP PATTERNS  (enforced, not just recognized)
#
# Rule: a batch consisting ONLY of tools from one pattern key is valid.
#       A batch mixing tools from DIFFERENT pattern keys is REJECTED.
#       Tools from no pattern key in an otherwise-pattern batch are REJECTED.
# ──────────────────────────────────────────────────────────────────────────────

MULTI_STEP_PATTERNS: Dict[str, List[str]] = {
    "SA_CONSTRUCTION": [
        "create_system_actor",
        "create_system_function",
        "allocate_system_function",
        "create_capability",
        "involve_actor_in_capability",
        "create_sab_diagram",
    ],
    "LA_CONSTRUCTION": [
        "create_logical_component",
        "allocate_logical_function",
        "create_lab_diagram",
        "transition_system_function",
        "transition_system_actor",
    ],
    "PA_HARDWARE": [
        "create_node_pc",
        "create_behaviour_node_pc",
        "deploy_behavior_pc",
        "create_pa_hardware_module",
        "create_physical_link",
        "create_pab_diagram",
    ],
    "PA_FUNCTIONS": [
        "create_physical_function",
        "allocate_physical_function",
        "create_and_allocate_physical_function",
    ],
    "WIRING": [
        "create_functional_exchange",
        "create_component_exchange",
        "allocate_functional_exchange",
        "set_component_exchange_kind",
    ],
}

# Tools that are ordering-anchors: they must come BEFORE allocation tools
CREATION_TOOLS = frozenset({
    "create_system_actor", "create_system_function",
    "create_logical_component",
    "create_physical_component", "create_node_pc",
    "create_behaviour_node_pc", "create_physical_function",
    "create_physical_actor", "create_capability",
})

ALLOCATION_TOOLS = frozenset({
    "allocate_system_function", "allocate_logical_function",
    "allocate_physical_function", "deploy_behavior_pc",
    "involve_actor_in_capability", "allocate_functional_exchange",
    "create_functional_exchange", "create_component_exchange",
    "create_physical_link", "create_and_allocate_physical_function",
})

# Maps tools to the argument keys that reference OTHER elements
# which MUST already exist in the model/batch before this tool runs.
# Diagram tools are intentionally EXCLUDED from this map:
# The Analyzer guarantees diagrams run at Priority 2 (LAST), so by
# the time any diagram tool runs, all elements already exist.
DEPENDENCY_KEY_MAP: Dict[str, List[str]] = {
    # Allocation tools — both the subject AND the target must exist
    "allocate_system_function":              ["function_name", "component_name"],
    "allocate_logical_function":             ["function_name", "component_name"],
    "allocate_physical_function":            ["function_name", "component_name"],
    "allocate_functional_exchange":          ["functional_exchange_name", "component_exchange_name"],
    "involve_actor_in_capability":           ["capability_name", "actor_name"],
    "deploy_behavior_pc":                    ["behavior_pc_name", "node_pc_name"],

    # Wiring/linkage tools — source and target elements must exist
    "create_functional_exchange":            ["source_function_name", "target_function_name"],
    "create_component_exchange":             ["source_component_name", "target_component_name"],
    "create_physical_link":                  ["source_node_name", "target_node_name"],

    # Hierarchy tools — parent container must exist before child
    "create_behaviour_node_pc":              ["parent_node_name"],
    "create_and_allocate_physical_function": ["function_name", "component_name"],
}

DIAGRAM_TOOLS = frozenset({
    "create_sab_diagram", "create_lab_diagram",
    "create_pab_diagram", "refresh_diagram", "refresh_diagrams",
})

# Required arguments per tool — enforced by Validator, not MCP JSON Schema.
# This prevents cryptic "Input validation error: 'X' is a required property" crashes.
REQUIRED_ARGS_MAP: Dict[str, List[str]] = {
    "create_project":                       ["name"],
    "open_session":                         ["name"],
    "close_session":                        ["name"],
    "create_logical_component":             ["name"],
    "create_physical_component":            ["name"],
    "create_physical_actor":                ["name"],
    "create_lab_diagram":                   ["name"],
    "create_pab_diagram":                   ["name"],
    "create_node_pc":                       ["diagram_name", "name"],
    "create_behaviour_node_pc":             ["diagram_name", "parent_node_name", "name"],
    "create_system_actor":                  ["name"],
    "create_system_function":               ["name"],
    "allocate_system_function":             ["function_name", "component_name"],
    "create_sab_diagram":                   ["name"],
    "transition_system_function":           ["name"],
    "transition_system_actor":              ["name"],
    "transition_logical_actor_to_physical": ["name"],
    "refresh_diagram":                      ["name"],
    "allocate_logical_function":            ["function_name", "component_name"],
    "create_functional_exchange":           ["source_function_name", "target_function_name", "name"],
    "create_component_exchange":            ["source_component_name", "target_component_name", "name"],
    "create_capability":                    ["name"],
    "involve_actor_in_capability":          ["capability_name", "actor_name"],
    "set_component_exchange_kind":          ["exchange_name", "kind_literal"],
    "create_physical_link":                 ["source_node_name", "target_node_name", "name"],
    "transition_entire_layer":              ["direction"],
    "allocate_functional_exchange":         ["functional_exchange_name", "component_exchange_name"],
    "deploy_behavior_pc":                   ["behavior_pc_name", "node_pc_name"],
    "create_physical_function":             ["name"],
    "allocate_physical_function":           ["function_name", "component_name"],
    "create_and_allocate_physical_function":["function_name", "component_name"],
    "create_pa_hardware_module":            ["diagram_name", "node_name"],
    "setup_sa_layer":                       ["actors", "functions"],
    "execute_batch":                        ["commands"],
    # batch lifecycle — no required args (skip_refresh is optional)
    "begin_batch":     [],
    "end_batch":       [],
    "force_end_batch": [],
}

