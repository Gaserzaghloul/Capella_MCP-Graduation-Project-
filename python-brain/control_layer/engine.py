import sys
from typing import Dict, Any, List
from .analyzer import Analyzer
from .planner import Planner
from .validator import Validator, ValidationError
from .executor import Executor
from .rules import ExecutionPlan, TransactionStatus


class ControlLayerEngine:
    """
    Hardened orchestrator for the Capella MCP Control Layer.

    EXECUTION POLICY
    ────────────────
    The Control Layer enforces identical behaviour across ALL LLM agents
    (Claude, Cursor, GPT, etc.) by upgrading every request to the optimal
    execution path, regardless of how the LLM chose to call it.

    1. Direct execute_batch call
       → full validated BATCH pipeline → 1 Py4J TCP call

    2. begin_batch / atomic ops / end_batch    ← auto-upgraded
       → ops are buffered silently during accumulation mode
       → end_batch flushes ALL buffered ops through the SAME
         validated BATCH pipeline → 1 Py4J TCP call
       Result: IDENTICAL performance to approach 1.

    3. Single atomic call (ATOMIC tools, session tools, etc.)
       → direct ATOMIC dispatch

    Failure policy
    ──────────────
    Any failure at any stage immediately stops execution.
    No partial results are applied.
    The agent receives: TRANSACTION FAILED [step N]: <reason>
    """

    def __init__(self, hands_gateway):
        self.analyzer  = Analyzer()
        self.planner   = Planner()
        self.validator = Validator()
        self.executor  = Executor(hands_gateway)

    # ── PUBLIC ENTRY POINT ────────────────────────────────────────────────────

    async def execute_request(self, tool_name: str, arguments: dict) -> str:
        """
        Central entry point.  Returns a plain string consumed by mcp_server.py.
        All routing decisions are made here — the LLM never needs to think about
        which execution path is optimal.
        """

        # ── NORMAL PIPELINE ───────────────────────────────────────────────────
        return await self._run_pipeline(tool_name, arguments)

    # ── PIPELINE ──────────────────────────────────────────────────────────────

    async def _run_pipeline(self, tool_name: str, arguments: dict) -> str:
        """
        Full deterministic 4-stage pipeline.
        Used both for normal calls and for flushed accumulation batches.
        """

        # STAGE 1: Analyze
        analyzed = self.analyzer.analyze(tool_name, arguments)

        # STAGE 2: Plan
        try:
            plan: ExecutionPlan = self.planner.plan(analyzed)
        except Exception as exc:
            return f"PLANNING ERROR: {exc}"

        # STAGE 3: Hard Validation (fail-fast)
        try:
            self.validator.validate(plan)
        except ValidationError as exc:
            step_info = (f" [step {exc.failing_step}]"
                         if exc.failing_step is not None and exc.failing_step >= 0
                         else "")
            return f"TRANSACTION FAILED{step_info}: {exc}"
        except Exception as exc:
            return f"SYSTEM ERROR (Validation): {exc}"

        # STAGE 4: Execute
        try:
            return await self.executor.execute(plan)
        except RuntimeError as exc:
            return f"TRANSACTION FAILED: {exc}"
        except Exception as exc:
            return f"EXECUTION ERROR: {exc}"
