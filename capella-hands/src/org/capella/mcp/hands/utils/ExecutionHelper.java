package org.capella.mcp.hands.utils;

import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.resources.IResource;

/**
 * Helper for executing EMF operations on the correct thread and managing
 * workspace refreshes.
 *
 * BATCH MODE: Call beginBatch() before a sequence of operations, then
 * endBatch() when done. All individual save()s and refreshWorkspace()
 * calls made inside delegators are no-ops while batch mode is active,
 * collapsing N saves into a single flush at the outermost endBatch().
 *
 * NESTED BATCHES are safe: a ref-count tracks depth so that inner
 * endBatch() calls (e.g. inside merged tools like
 * createAndAllocatePhysicalFunction) do NOT flush the save prematurely
 * when called from inside an outer begin_batch / end_batch bracket.
 */
public class ExecutionHelper {

    // ── Batch-mode state (ref-counted) ──────────────────────────────────────
    private static volatile int batchDepth = 0;

    /** Returns true when batch mode is active at any nesting level. */
    public static boolean isDeferSave() {
        return batchDepth > 0;
    }

    /**
     * Enter batch mode (or increment depth for nested calls).
     * All subsequent refreshWorkspace() and save() calls are suppressed
     * until the outermost endBatch() is called.
     */
    public static void beginBatch() {
        batchDepth++;
    }

    /**
     * Exit one level of batch mode.
     * Flushes ONE save + ONE workspace refresh ONLY when the outermost
     * batch closes (batchDepth reaches 0). Inner calls (nested batch) are
     * no-ops on the I/O side, ensuring merged tools do not accidentally
     * flush a save mid-outer-batch.
     *
     * @return status message (includes depth info for debugging)
     */
    public static String endBatch() {
        return endBatch(false);
    }

    public static String endBatch(boolean skipRefresh) {
        if (batchDepth <= 0) {
            // Guard against unmatched endBatch() calls
            batchDepth = 0;
            return "BATCH_END WARNING: endBatch() called without matching beginBatch().";
        }
        batchDepth--;
        if (batchDepth > 0) {
            // Still inside an outer batch — do NOT flush yet
            return "BATCH_INNER_END: still inside outer batch (depth=" + batchDepth + "), save deferred.";
        }
        // Outermost batch closed — flush once
        return flushSaveAndRefresh(skipRefresh);
    }

    /**
     * Force-flush save + refresh regardless of batch depth.
     * Use only in exceptional error-recovery scenarios.
     */
    public static String forceEndBatch() {
        batchDepth = 0;
        return flushSaveAndRefresh(false);
    }

    private static String flushSaveAndRefresh(boolean skipRefresh) {
        try {
            org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session != null) {
                session.save(new org.eclipse.core.runtime.NullProgressMonitor());
            }
            if (!skipRefresh) {
                refreshWorkspace();
                return "BATCH_END: saved and refreshed successfully.";
            } else {
                return "BATCH_END: saved successfully (Lazy Mode: refresh skipped).";
            }
        } catch (Exception e) {
            return "BATCH_END ERROR: " + e.getMessage();
        }
    }

    // ── Timed command execution (Parameter 2: lock_ms) ────────────────────

    /**
     * Execute a RecordingCommand with precise lock-overhead measurement.
     * lock_ms = time(execute()) - time(doExecute body) using System.nanoTime().
     *
     * @param domain the transactional editing domain
     * @param label  human-readable label for the command
     * @param logic  the business logic to run inside the transaction
     */
    public static void executeWithMetrics(
            org.eclipse.emf.transaction.TransactionalEditingDomain domain,
            String label,
            Runnable logic) {
        final long[] logicNanos = {0};
        long beforeExec = System.nanoTime();
        domain.getCommandStack().execute(
                new org.eclipse.emf.transaction.RecordingCommand(domain, label) {
                    @Override
                    protected void doExecute() {
                        long logicStart = System.nanoTime();
                        logic.run();
                        logicNanos[0] = System.nanoTime() - logicStart;
                    }
                });
        long totalExecNanos = System.nanoTime() - beforeExec;
        long lockOverhead = totalExecNanos - logicNanos[0];
        MetricsAccumulator.addLockNanos(lockOverhead);
        MetricsAccumulator.addLogicNanos(logicNanos[0]);
    }

    /**
     * Execute an AbstractCommand via ExecutionManager with precise lock-overhead measurement.
     * lock_ms = time(em.execute()) - time(run body) using System.nanoTime().
     *
     * @param em    the Capella execution manager
     * @param logic the business logic to run inside the transaction
     */
    public static void executeWithMetrics(
            org.polarsys.capella.common.ef.ExecutionManager em,
            Runnable logic) {
        final long[] logicNanos = {0};
        long beforeExec = System.nanoTime();
        em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
            @Override
            public void run() {
                long logicStart = System.nanoTime();
                logic.run();
                logicNanos[0] = System.nanoTime() - logicStart;
            }

            @Override
            public boolean isReadOnly() {
                return false;
            }
        });
        long totalExecNanos = System.nanoTime() - beforeExec;
        long lockOverhead = totalExecNanos - logicNanos[0];
        MetricsAccumulator.addLockNanos(lockOverhead);
        MetricsAccumulator.addLogicNanos(logicNanos[0]);
    }

    // ── Thread dispatch ──────────────────────────────────────────────────────

    /**
     * Executes a runnable on the UI thread if the workbench is running,
     * otherwise executes it directly (e.g., in headless CI environments).
     */
    public static void runSafe(Runnable runnable) {
        try {
            Class<?> platformUiClass = Class.forName("org.eclipse.ui.PlatformUI");
            Boolean running = (Boolean) platformUiClass.getMethod("isWorkbenchRunning").invoke(null);
            if (Boolean.TRUE.equals(running)) {
                Object workbench = platformUiClass.getMethod("getWorkbench").invoke(null);
                Object display = workbench.getClass().getMethod("getDisplay").invoke(workbench);
                display.getClass().getMethod("syncExec", Runnable.class).invoke(display, runnable);
                return;
            }
            runnable.run();
        } catch (Exception e) {
            // Fallback for headless/missing-UI environments.
            runnable.run();
        }
    }

    // ── Workspace refresh ────────────────────────────────────────────────────

    /**
     * Refreshes the local workspace to ensure Sirius and Capella see changes.
     * No-op when batch mode is active at any depth (batchDepth > 0).
     */
    public static void refreshWorkspace() {
        if (batchDepth > 0)
            return; // deferred — skip until outermost endBatch()
        try {
            ResourcesPlugin.getWorkspace().getRoot()
                    .refreshLocal(IResource.DEPTH_INFINITE, null);
        } catch (Exception e) {
            System.err.println("[JAVA] Refresh failed: " + e.getMessage());
        }
    }
}
