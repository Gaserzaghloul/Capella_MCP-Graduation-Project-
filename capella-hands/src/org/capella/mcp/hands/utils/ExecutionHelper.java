package org.capella.mcp.hands.utils;

import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.resources.IResource;

public class ExecutionHelper {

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

    /**
     * Refreshes the local workspace to ensure Sirius and Capella see changes.
     */
    public static void refreshWorkspace() {
        try {
            ResourcesPlugin.getWorkspace().getRoot()
                    .refreshLocal(IResource.DEPTH_INFINITE, null);
        } catch (Exception e) {
            System.err.println("[JAVA] Refresh failed: " + e.getMessage());
        }
    }
}
