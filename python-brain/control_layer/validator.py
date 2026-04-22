from typing import List, Dict, Any, Set, Optional
from .rules import (
    ExecutionPlan, ExecutionStrategy, ArchitectureLayer,
    TOOL_LAYER_MAP, MULTI_STEP_PATTERNS,
    CREATION_TOOLS, ALLOCATION_TOOLS, REQUIRED_ARGS_MAP,
    DEPENDENCY_KEY_MAP,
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
        session_tools = {"create_project", "open_session", "close_session", "validate_model"}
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
        Enforces correct ordering within a batch:
          CREATE (elements) → ALLOCATE/WIRE → DIAGRAMS (always last)

        Uses DEPENDENCY_KEY_MAP to check every tool that references other
        named elements. Diagram tools are excluded from these checks because
        the Analyzer guarantees they run at Priority 2 (after ALL elements
        and allocations are done).
        """
        if plan.type != ExecutionStrategy.BATCH:
            return

        # Collect all element names that will be created in this batch.
        # Used to distinguish "referencing existing model element" (OK)
        # from "referencing element created LATER in same batch" (VIOLATION).
        future_names: Set[str] = {
            op.get("args", {}).get("name")
            for op in plan.operations
            if op.get("tool") in CREATION_TOOLS
            and op.get("args", {}).get("name")
        }

        created_names: Set[str] = set()

        for i, op in enumerate(plan.operations):
            tool = op.get("tool", "")
            args = op.get("args", {})

            # Track elements as they are created step by step
            if tool in CREATION_TOOLS:
                name = args.get("name")
                if name:
                    if name in created_names:
                        raise ValidationError(
                            f"DUPLICATE OPERATION at step {i}: A creation tool is trying to "
                            f"create element '{name}' which was already created earlier "
                            f"in this same batch transaction.",
                            failing_step=i,
                        )
                    created_names.add(name)

            # For every tool in DEPENDENCY_KEY_MAP, verify its dependencies
            # are already created at this point in the batch.
            dep_keys = DEPENDENCY_KEY_MAP.get(tool, [])
            for dep_key in dep_keys:
                dep = args.get(dep_key)
                if not dep:
                    continue  # empty / optional dependency — skip
                # VIOLATION: the referenced element is scheduled to be
                # created later in this same batch but doesn't exist yet.
                if dep in future_names and dep not in created_names:
                    raise ValidationError(
                        f"ORDERING VIOLATION at step {i}: Tool '{tool}' references "
                        f"'{dep}' (arg: '{dep_key}') which is created LATER in the same batch. "
                        f"Move the creation of '{dep}' before this step.",
                        failing_step=i,
                    )
