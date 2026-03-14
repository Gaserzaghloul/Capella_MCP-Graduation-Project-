package org.capella.mcp.hands.utils;

import org.eclipse.ui.PlatformUI;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.resources.IResource;

public class ExecutionHelper {

    /**
     * Executes a runnable on the UI thread if the workbench is running,
     * otherwise executes it directly (e.g., in headless CI environments).
     */
    public static void runSafe(Runnable runnable) {
        try {
            if (PlatformUI.isWorkbenchRunning()) {
                PlatformUI.getWorkbench().getDisplay().syncExec(runnable);
            } else {
                runnable.run();
            }
        } catch (Exception e) {
            // Fallback for headless environments where PlatformUI might fail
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
