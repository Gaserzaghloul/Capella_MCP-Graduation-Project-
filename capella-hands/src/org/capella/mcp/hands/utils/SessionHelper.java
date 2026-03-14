package org.capella.mcp.hands.utils;

import java.util.Collection;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.business.api.session.SessionManager;
import org.eclipse.sirius.business.api.componentization.ViewpointRegistry;
import org.eclipse.sirius.viewpoint.DRepresentation;
import org.eclipse.sirius.diagram.DNode;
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
    public static Session getActiveSession() {
        System.out.println("[JAVA] \ud83d\udd0d Searching for active Capella sessions...");
        try {
            Collection<Session> sessions = SessionManager.INSTANCE
                    .getSessions();
            if (sessions == null || sessions.isEmpty()) {
                System.err.println("[JAVA] \u26a0\ufe0f No Sirius sessions found!");
                return null;
            }

            // Heuristic: If multiple sessions exist, try to find one that isn't 'Empty'
            // or just log all of them so we can debug.
            System.out.println("[JAVA] Found " + sessions.size() + " sessions.");
            for (Session s : sessions) {
                System.out.println(
                        "[JAVA] - Session ID: " + s.getID() + " [Resource: " + s.getSessionResource().getURI() + "]");
            }

            // For now, we still return the first one, but the logging will help us
            // understand
            // if the wrong one is being picked. In a future update, we can pass projectName
            // through all MCP tools.
            Session session = sessions.iterator().next();
            System.out.println("[JAVA] \u2705 Selected Session: " + session.getID());
            return session;
        } catch (Exception e) {
            System.err.println("[JAVA] \u274c Error during session discovery: " + e.getMessage());
            return null;
        }
    }

    public static Session getSessionForProject(String projectName) {
        for (Session s : SessionManager.INSTANCE.getSessions()) {
            if (s.getSessionResource().getURI().toString().contains(projectName)) {
                return s;
            }
        }
        return null;
    }

    /**
     * Opens a specific session by project name.
     */
    public static Session openSession(String projectName) throws Exception {
        org.eclipse.core.resources.IProject project = org.eclipse.core.resources.ResourcesPlugin.getWorkspace()
                .getRoot().getProject(projectName);
        if (!project.exists()) {
            throw new Exception("Project '" + projectName + "' not found in workspace.");
        }

        URI sessionURI = URI.createPlatformResourceURI(projectName + "/" + projectName + ".aird", true);
        Session session = SessionManager.INSTANCE.getSession(sessionURI,
                new NullProgressMonitor());

        if (session != null && !session.isOpen()) {
            session.open(new NullProgressMonitor());
        }
        return session;
    }

    /**
     * Activates a viewpoint by name if it's not already active.
     */
    public static void activateViewpoint(Session session,
            String viewpointName) {
        System.out.println("[JAVA] \ud83d\udd04 activateViewpoint REQUESTED: " + viewpointName);
        Viewpoint viewpoint = null;
        for (Viewpoint vp : ViewpointRegistry.getInstance().getViewpoints()) {
            if (viewpointName.equals(vp.getName()) || viewpointName.equals(vp.getLabel())) {
                viewpoint = vp;
                break;
            }
        }

        // Fallback for standard Capella viewpoints if labels/names didn't match exactly
        if (viewpoint == null) {
            String technicalName = null;
            if (viewpointName.toLowerCase().contains("system analysis")) technicalName = "org.polarsys.capella.core.viewpoint.ctx";
            else if (viewpointName.toLowerCase().contains("logical architecture")) technicalName = "org.polarsys.capella.core.viewpoint.la";
            else if (viewpointName.toLowerCase().contains("physical architecture")) technicalName = "org.polarsys.capella.core.viewpoint.pa";
            else if (viewpointName.toLowerCase().contains("operational analysis")) technicalName = "org.polarsys.capella.core.viewpoint.oa";

            if (technicalName != null) {
                System.out.println("[JAVA]   - Using Technical Fallback: " + technicalName);
                for (Viewpoint vp : ViewpointRegistry.getInstance().getViewpoints()) {
                    if (technicalName.equals(vp.getName())) {
                        viewpoint = vp;
                        break;
                    }
                }
            }
        }

        if (viewpoint != null) {
            ViewpointSelectionCallback callback = new ViewpointSelectionCallback();
            callback.selectViewpoint(viewpoint, session, new NullProgressMonitor());
            System.out.println("[JAVA] \u2705 Activated '" + viewpoint.getName() + "' viewpoint.");
            
            // DIAGNOSTIC: Verify if it's now in the selected list
            boolean isSelected = session.getSelectedViewpoints(false).contains(viewpoint);
            System.out.println("[JAVA]   - Is now selected in session? " + isSelected);
        } else {
            System.err.println("[JAVA] \u274c Viewpoint '" + viewpointName + "' not found.");
            // Log ALL available viewpoints to help debug
            System.out.println("[JAVA] Available Viewpoints in Registry:");
            for (Viewpoint vp : ViewpointRegistry.getInstance().getViewpoints()) {
                System.out.println("[JAVA]   - " + vp.getName() + " [" + vp.getLabel() + "]");
            }
        }
    }
}
