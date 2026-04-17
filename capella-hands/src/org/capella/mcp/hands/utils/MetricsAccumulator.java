package org.capella.mcp.hands.utils;

/**
 * Thread-local accumulator for fine-grained timing metrics.
 *
 * Delegators call {@code addLockNanos()} and {@code addRefreshNanos()}
 * from inside their operations. The {@code timedExecute()} wrapper in
 * CapellaEntryPoint reads and resets the accumulator after the
 * delegator returns.
 *
 * Parameter 2 — lock_ms:
 *   Time spent acquiring and releasing transactional locks.
 *   Measured ONLY around the lock mechanism (em.execute / commandStack.execute),
 *   NOT including business logic inside.
 *
 * Parameter 3 — refresh_ms:
 *   Time spent updating diagrams in the UI.
 *   Measured ONLY around the refresh API call (DialectManager.refresh),
 *   NOT including model logic or save operations.
 *
 * All timings use System.nanoTime() for maximum precision.
 */
public final class MetricsAccumulator {

    // ── Accumulated nanos for the current tool call ─────────────────────────
    private static volatile long lockNanos = 0;
    private static volatile long refreshNanos = 0;
    private static volatile long logicNanos = 0;

    /** Reset all accumulators. Call at the START of timedExecute(). */
    public static void reset() {
        lockNanos = 0;
        refreshNanos = 0;
        logicNanos = 0;
    }

    // ── Lock (Parameter 2) ──────────────────────────────────────────────────

    /** Add lock overhead nanos (em.execute time MINUS business logic time). */
    public static void addLockNanos(long nanos) {
        lockNanos += nanos;
    }

    public static long getLockNanos() {
        return lockNanos;
    }

    // ── Refresh (Parameter 3) ────────────────────────────────────────────────

    /** Add refresh nanos (DialectManager.refresh time ONLY). */
    public static void addRefreshNanos(long nanos) {
        refreshNanos += nanos;
    }

    public static long getRefreshNanos() {
        return refreshNanos;
    }

    // ── Logic ────────────────────────────────────────────────────────────────

    /** Add pure business-logic nanos. */
    public static void addLogicNanos(long nanos) {
        logicNanos += nanos;
    }

    public static long getLogicNanos() {
        return logicNanos;
    }

    // ── Convenience: millis ──────────────────────────────────────────────────

    public static double getLockMs() {
        return lockNanos / 1_000_000.0;
    }

    public static double getRefreshMs() {
        return refreshNanos / 1_000_000.0;
    }

    public static double getLogicMs() {
        return logicNanos / 1_000_000.0;
    }
}
