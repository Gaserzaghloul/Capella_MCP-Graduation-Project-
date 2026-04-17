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

        # ── Accumulation state (used when LLM calls begin_batch / end_batch) ──
        self._accumulating: bool = False
        self._op_buffer: List[Dict[str, Any]] = []
        self._skip_refresh_on_flush: bool = False

    # ── PUBLIC ENTRY POINT ────────────────────────────────────────────────────

    async def execute_request(self, tool_name: str, arguments: dict) -> str:
        """
        Central entry point.  Returns a plain string consumed by mcp_server.py.
        All routing decisions are made here — the LLM never needs to think about
        which execution path is optimal.
        """

        # ── BATCH LIFECYCLE INTERCEPTION ──────────────────────────────────────
        # These three tools do NOT pass through the normal pipeline.
        # They manage the accumulation state inside the Control Layer.

        if tool_name == "begin_batch":
            return self._begin_accumulation()

        if tool_name == "end_batch":
            skip = arguments.get("skip_refresh", False)
            return await self._flush_accumulation(skip_refresh=skip)

        if tool_name == "force_end_batch":
            return self._force_clear_accumulation()

        # ── ACCUMULATION MODE ─────────────────────────────────────────────────
        # LLM is inside a begin_batch/end_batch sequence.
        # Buffer the op; DO NOT execute yet.
        if self._accumulating:
            self._op_buffer.append({"tool": tool_name, "args": arguments})
            print(f"[CONTROL LAYER] 📦 Buffered ({len(self._op_buffer)}): '{tool_name}'", file=sys.stderr)
            return (f"BUFFERED [step {len(self._op_buffer)}]: "
                    f"'{tool_name}' queued. Call end_batch to execute all buffered ops.")

        # ── NORMAL PIPELINE ───────────────────────────────────────────────────
        return await self._run_pipeline(tool_name, arguments)

    # ── ACCUMULATION HELPERS ──────────────────────────────────────────────────

    def _begin_accumulation(self) -> str:
        if self._accumulating:
            return ("WARNING: Already in accumulation mode. "
                    "Call end_batch or force_end_batch before starting a new batch.")
        self._accumulating = True
        self._op_buffer = []
        print("[CONTROL LAYER] 📦 Accumulation mode STARTED — "
              "ops will be buffered and executed atomically on end_batch.", file=sys.stderr)
        return ("BATCH_STARTED: Accumulation mode active. "
                "All subsequent tool calls will be buffered until end_batch is called. "
                "They will then be sent as a single optimised execute_batch transaction.")

    async def _flush_accumulation(self, skip_refresh: bool = False) -> str:
        if not self._accumulating:
            return "WARNING: end_batch called but no batch was started. Nothing to flush."

        ops = self._op_buffer.copy()
        self._accumulating = False
        self._op_buffer.clear()

        if not ops:
            return "BATCH_COMPLETED: Batch ended but no operations were buffered."

        print(f"[CONTROL LAYER] 🚀 Flushing {len(ops)} buffered ops "
              f"as a single validated execute_batch call (skip_refresh={skip_refresh})", file=sys.stderr)

        # Route through the full validated BATCH pipeline —
        # identical to what happens when the LLM calls execute_batch directly.
        return await self._run_pipeline(
            "execute_batch",
            {"commands": ops, "skip_refresh": skip_refresh}
        )

    def _force_clear_accumulation(self) -> str:
        """
        Emergency recovery.
        Discards buffered ops and resets state without executing anything.
        Also calls Java forceEndBatch() in case Java is stuck in batch mode
        from a previous session that crashed.
        """
        discarded = len(self._op_buffer)
        self._accumulating = False
        self._op_buffer.clear()
        print("[CONTROL LAYER] ⚠️  force_end_batch: accumulation state cleared.", file=sys.stderr)
        try:
            result = str(self.executor.hands.forceEndBatch())
            return (f"FORCE_BATCH_CLEARED: {discarded} buffered op(s) discarded (not executed). "
                    f"Java batch state reset: {result}")
        except Exception as exc:
            return (f"FORCE_BATCH_CLEARED: {discarded} buffered op(s) discarded. "
                    f"Java forceEndBatch call failed: {exc}")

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
