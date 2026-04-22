from typing import List, Dict, Any
from .rules import ArchitectureLayer, TOOL_LAYER_MAP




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

            # ── LAYER DETECTION ───────────────────────────────────────────────
            layers = {TOOL_LAYER_MAP.get(op.get("tool"), ArchitectureLayer.CROSS_LAYER) for op in clean_ops}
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
                "operations":  clean_ops,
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
