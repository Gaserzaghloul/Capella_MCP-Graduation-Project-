from typing import List, Dict, Any
from .rules import ArchitectureLayer, TOOL_LAYER_MAP

# Tools that must be sorted before allocation tools during canonicalization
_CREATION_PRIORITY = 0
_ALLOCATION_PRIORITY = 1
_DIAGRAM_PRIORITY = 2
_DEFAULT_PRIORITY = 1

def _tool_priority(tool: str) -> int:
    from .rules import CREATION_TOOLS, ALLOCATION_TOOLS, DIAGRAM_TOOLS
    if tool in CREATION_TOOLS:
        return _CREATION_PRIORITY
    if tool in ALLOCATION_TOOLS:
        return _ALLOCATION_PRIORITY
    if tool in DIAGRAM_TOOLS:
        return _DIAGRAM_PRIORITY
    return _DEFAULT_PRIORITY


class Analyzer:
    """
    Deterministic rule-based analyzer.
    Normalizes and canonicalizes operations so that
    SAME input (even if ordered differently) → SAME analyzed output.
    """

    def analyze(self, name: str, arguments: dict) -> Dict[str, Any]:
        is_batch    = (name == "execute_batch")
        is_workflow = (name == "setup_sa_layer")

        if is_batch:
            raw_ops = arguments.get("commands", [])
            # ── NORMALIZATION ─────────────────────────────────────────────────
            # Step 1: strip unknown / None tool entries
            clean_ops = [
                op for op in raw_ops
                if op.get("tool") and isinstance(op.get("args", {}), dict)
            ]
            # Step 2: canonicalize ordering (create → allocate → diagram)
            #         within the same priority group keep original order (stable sort)
            canonical_ops = sorted(clean_ops, key=lambda op: _tool_priority(op.get("tool", "")))

            # ── LAYER DETECTION ───────────────────────────────────────────────
            layers = {TOOL_LAYER_MAP.get(op.get("tool"), ArchitectureLayer.CROSS_LAYER) for op in canonical_ops}
            pure_layers = layers - {ArchitectureLayer.GENERAL}

            if not pure_layers:
                final_layer = ArchitectureLayer.GENERAL
            elif len(pure_layers) > 1:
                final_layer = ArchitectureLayer.CROSS_LAYER
            else:
                final_layer = list(pure_layers)[0]

            return {
                "name":        "execute_batch",
                "args":        arguments,
                "layer":       final_layer,
                "operations":  canonical_ops,
                "is_batch":    True,
                "is_workflow": False,
            }

        # Single tool call (atomic or workflow)
        layer = TOOL_LAYER_MAP.get(name, ArchitectureLayer.CROSS_LAYER)
        return {
            "name":        name,
            "args":        arguments,
            "layer":       layer,
            "operations":  [{"tool": name, "args": arguments}],
            "is_batch":    False,
            "is_workflow": is_workflow,
        }
