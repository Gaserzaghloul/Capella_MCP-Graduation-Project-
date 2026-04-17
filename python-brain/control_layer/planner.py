import logging
from typing import Dict, Any, List
from .rules import ArchitectureLayer, ExecutionStrategy, ExecutionPlan, WORKFLOW_MAP

logger = logging.getLogger(__name__)

class Planner:
    """
    Deterministic rule-based planner.
    SAME input -> SAME ExecutionPlan always.
    """

    def plan(self, analyzed_request: Dict[str, Any]) -> ExecutionPlan:
        """
        Creates a formal ExecutionPlan based on analyzed intent and metadata.
        """
        name = analyzed_request["name"]
        args = analyzed_request["args"]
        layer = analyzed_request["layer"]
        operations = analyzed_request["operations"]
        is_batch = analyzed_request["is_batch"]
        is_workflow = analyzed_request["is_workflow"]

        # 1. Strategy Assignment
        if is_workflow:
            strategy = ExecutionStrategy.WORKFLOW
            selected_tool = name
        elif is_batch:
            # Check if this batch can be optimized into a workflow
            # Logic for future: if all operations in batch match SA_CONSTRUCTION, 
            # we could swap BATCH for WORKFLOW 'setup_sa_layer'.
            strategy = ExecutionStrategy.BATCH
            selected_tool = "execute_batch"
        else:
            strategy = ExecutionStrategy.ATOMIC
            selected_tool = name

        # 2. Construction of the Formal Plan
        plan = ExecutionPlan(
            type=strategy,
            layer=layer,
            operations=operations,
            selected_tool=selected_tool,
            skip_refresh=args.get("skip_refresh", False) if is_batch else False
        )

        # 3. Deterministic Debug Logging
        self._log_plan(plan)

        return plan

    def _log_plan(self, plan: ExecutionPlan):
        """Prints the ExecutionPlan for transparency and debugging."""
        import sys
        print(f"\n[CONTROL LAYER] 🚀 Plan Selected:", file=sys.stderr)
        print(f"   Strategy: {plan.type.value}", file=sys.stderr)
        print(f"   Layer:    {plan.layer.value}", file=sys.stderr)
        print(f"   Tool:     {plan.selected_tool}", file=sys.stderr)
        print(f"   Ops Count: {len(plan.operations)}", file=sys.stderr)
        print("-" * 30, file=sys.stderr)
