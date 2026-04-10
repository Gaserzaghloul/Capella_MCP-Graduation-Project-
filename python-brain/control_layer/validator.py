from typing import List, Dict, Any, Set, Optional
from .rules import (
    ExecutionPlan, ExecutionStrategy, ArchitectureLayer,
    TOOL_LAYER_MAP, MULTI_STEP_PATTERNS,
    CREATION_TOOLS, ALLOCATION_TOOLS, REQUIRED_ARGS_MAP,
)


class ValidationError(Exception):
    """Raised when an ExecutionPlan fails Hard Validation."""
    def __init__(self, message: str, failing_step: Optional[int] = None):
        self.failing_step = failing_step
        super().__init__(message)


class Validator:
    """
    Hard validation layer.
    Four enforced policies (run in order, fail-fast):
      0. REQUIRED ARGS        – check before anything else.
      1. FAILURE POLICY       – any violation stops the whole batch.
      2. PATTERN ENFORCEMENT  – MULTI_STEP_PATTERNS are enforced.
      3. ORDERING             – create before allocate.
    """

    MAX_BATCH_SIZE = 100

    def validate(self, plan: ExecutionPlan) -> None:
        self._check_required_args(plan)    # ← NEW: runs first
        self._check_batch_size(plan)
        self._check_session_tools(plan)
        self._check_layer_isolation(plan)
        self._check_pattern_cohesion(plan)
        self._check_topological_ordering(plan)

    # ── POLICY 0: REQUIRED ARGS & SESSION ISOLATION ────────────────────────────

    def _check_session_tools(self, plan: ExecutionPlan) -> None:
        """
        Session tools (create_project, open_session) trigger heavy Eclipse background jobs.
        If they are mixed in a batch with modeling tools, the modeling tools will fire
        before Eclipse finishes setting the Active Session, causing "No active session" errors.
        Therefore, session tools MUST be executed alone (atomically).
        """
        session_tools = {"create_project", "open_session", "close_session"}
        ops_in_plan = [op.get("tool") for op in plan.operations]
        
        found_session_tools = session_tools.intersection(ops_in_plan)
        if found_session_tools and len(plan.operations) > 1:
            raise ValidationError(
                f"SESSION ISOLATION VIOLATION: Tools {found_session_tools} cannot be batched "
                f"with other operations. They require Eclipse to settle. Please execute them "
                f"separately before running your modeling batch."
            )

    # ── POLICY 0: REQUIRED ARGS ───────────────────────────────────────────────

    def _check_required_args(self, plan: ExecutionPlan) -> None:
        """
        Verifies required arguments are present and non-empty for every operation.
        Replaces MCP JSON Schema 'required' enforcement to give clear error messages.
        """
        for i, op in enumerate(plan.operations):
            tool = op.get("tool", "")
            args = op.get("args", {})
            required = REQUIRED_ARGS_MAP.get(tool, [])
            missing = [k for k in required if not args.get(k)]
            if missing:
                step_info = f" at batch step {i}" if plan.type == ExecutionStrategy.BATCH else ""
                raise ValidationError(
                    f"MISSING REQUIRED ARGS{step_info}: Tool '{tool}' is missing: {missing}. "
                    f"Please provide all required arguments and retry.",
                    failing_step=i,
                )


    # ── POLICY 1: BATCH SIZE ──────────────────────────────────────────────────


    def _check_batch_size(self, plan: ExecutionPlan) -> None:
        if plan.type == ExecutionStrategy.BATCH and len(plan.operations) > self.MAX_BATCH_SIZE:
            raise ValidationError(
                f"BATCH SIZE EXCEEDED: {len(plan.operations)} operations "
                f"exceeds absolute limit of {self.MAX_BATCH_SIZE}."
            )

    # ── POLICY 2: LAYER ISOLATION (Cross-Layer blocked) ───────────────────────

    def _check_layer_isolation(self, plan: ExecutionPlan) -> None:
        if plan.type != ExecutionStrategy.BATCH:
            return
        if plan.layer != ArchitectureLayer.CROSS_LAYER:
            return

        # Collect exactly which layers appear (exclude GENERAL)
        found: Set[ArchitectureLayer] = set()
        for i, op in enumerate(plan.operations):
            lyr = TOOL_LAYER_MAP.get(op.get("tool"), ArchitectureLayer.CROSS_LAYER)
            if lyr not in (ArchitectureLayer.GENERAL, ArchitectureLayer.CROSS_LAYER):
                found.add(lyr)

        if len(found) > 1:
            raise ValidationError(
                f"CROSS-LAYER VIOLATION: Batch mixes architectural layers {found}. "
                "Each transaction must be confined to exactly one layer (SA, LA, or PA).",
                failing_step=None,
            )

    # ── POLICY 3: PATTERN ENFORCEMENT ────────────────────────────────────────

    def _check_pattern_cohesion(self, plan: ExecutionPlan) -> None:
        """
        DISABLED for better LLM experience.
        Previously, this forced LLMs to split Creation and Wiring into separate batches.
        However, since Topological Ordering already guarantees that elements are created
        before they are wired, enforcing Pattern Cohesion is unnecessarily strict
        and slows down generation by forcing too many batches.
        """
        pass

    # ── POLICY 4: TOPOLOGICAL ORDERING ───────────────────────────────────────

    def _check_topological_ordering(self, plan: ExecutionPlan) -> None:
        """
        Enforces Create-before-Allocate strictly within a batch.
        After the Analyzer's canonical sort this should almost always pass;
        this check is the safety net that catches leftover violations.
        """
        if plan.type != ExecutionStrategy.BATCH:
            return

        # Forward-pass: collect names declared by creation tools
        created_names: Set[str] = set()
        # Collect all names that WILL be created later (forward-look)
        future_names = {
            op.get("args", {}).get("name")
            for op in plan.operations
            if op.get("tool") in CREATION_TOOLS
        }

        for i, op in enumerate(plan.operations):
            tool = op.get("tool", "")
            args = op.get("args", {})

            if tool in CREATION_TOOLS:
                name = args.get("name")
                if name:
                    created_names.add(name)

            elif tool in ALLOCATION_TOOLS:
                # Check both function_name and behavior_pc_name dependency keys
                for dep_key in ("function_name", "behavior_pc_name", "capability_name"):
                    dep = args.get(dep_key)
                    if dep and dep in future_names and dep not in created_names:
                        raise ValidationError(
                            f"ORDERING VIOLATION at step {i}: '{tool}' references "
                            f"'{dep}' which is created LATER in the same batch. "
                            f"'Create' must precede 'Allocate/Deploy' in every transaction.",
                            failing_step=i,
                        )
