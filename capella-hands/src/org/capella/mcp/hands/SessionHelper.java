package org.capella.mcp.hands;

import java.util.Collection;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.business.api.session.SessionManager;
import org.eclipse.sirius.business.api.componentization.ViewpointRegistry;
import org.eclipse.sirius.viewpoint.description.Viewpoint;
import org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelectionCallback;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.common.util.URI;

/**
 * Helper class for managing Sirius sessions and viewpoints.
 */
public class SessionHelper {

    /**
     * Finds and returns the active Sirius session.
     */
    public static org.eclipse.sirius.business.api.session.Session getActiveSession() {
        System.out.println("[JAVA] \ud83d\udd0d Searching for active Capella sessions...");
        try {
            Collection<org.eclipse.sirius.business.api.session.Session> sessions = SessionManager.INSTANCE
                    .getSessions();
            if (sessions == null || sessions.isEmpty()) {
                System.err.println("[JAVA] \u26a0\ufe0f No Sirius sessions found!");
                return null;
            }
            // Returns the first managed session found
            org.eclipse.sirius.business.api.session.Session session = sessions.iterator().next();
            System.out.println("[JAVA] \u2705 Selected Session: " + session.getID());
            return session;
        } catch (Exception e) {
            System.err.println("[JAVA] \u274c Error during session discovery: " + e.getMessage());
            return null;
        }
    }

    /**
     * Opens a specific session by project name.
     */
    public static org.eclipse.sirius.business.api.session.Session openSession(String projectName) throws Exception {
        org.eclipse.core.resources.IProject project = org.eclipse.core.resources.ResourcesPlugin.getWorkspace()
                .getRoot().getProject(projectName);
        if (!project.exists()) {
            throw new Exception("Project '" + projectName + "' not found in workspace.");
        }

        URI sessionURI = URI.createPlatformResourceURI(projectName + "/" + projectName + ".aird", true);
        org.eclipse.sirius.business.api.session.Session session = SessionManager.INSTANCE.getSession(sessionURI,
                new NullProgressMonitor());

        if (session != null && !session.isOpen()) {
            session.open(new NullProgressMonitor());
        }
        return session;
    }

    /**
     * Activates a viewpoint by name if it's not already active.
     */
    public static void activateViewpoint(org.eclipse.sirius.business.api.session.Session session,
            String viewpointName) {
        Viewpoint viewpoint = null;
        for (Viewpoint vp : ViewpointRegistry.getInstance().getViewpoints()) {
            if (viewpointName.equals(vp.getName())) {
                viewpoint = vp;
                break;
            }
        }

        if (viewpoint != null) {
            ViewpointSelectionCallback callback = new ViewpointSelectionCallback();
            callback.selectViewpoint(viewpoint, session, new NullProgressMonitor());
            System.out.println("[JAVA] \u2705 Activated '" + viewpointName + "' viewpoint.");
        } else {
            System.err.println("[JAVA] \u274c Viewpoint '" + viewpointName + "' not found.");
        }
    }
}
