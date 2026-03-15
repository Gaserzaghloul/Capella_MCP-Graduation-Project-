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

    private static String activeProjectName = null;

    /**
     * Sets the active project name to target for subsequent operations.
     */
    public static void setActiveProjectName(String projectName) {
        System.out.println("[JAVA] \ud83d\udcc1 Active project set to: " + projectName);
        activeProjectName = projectName;
    }

    /**
     * Lists all open sessions and indicates which one is currently active.
     */
    public static String listOpenSessions() {
        Collection<Session> sessions = SessionManager.INSTANCE.getSessions();
        if (sessions == null || sessions.isEmpty()) {
            return "STATUS: No open Sirius sessions found.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("STATUS: Found ").append(sessions.size()).append(" open session(s):\n");

        for (Session session : sessions) {
            String uriStr = session.getSessionResource().getURI().toString();
            // Extract a simple project name from the URI if possible
            String simpleName = "Unknown";
            if (uriStr.contains("/")) {
                String[] parts = uriStr.split("/");
                for (String part : parts) {
                    if (part.endsWith(".aird")) {
                        simpleName = part.replace(".aird", "");
                        break;
                    }
                }
            }
            
            sb.append("- ").append(simpleName).append(" (URI: ").append(uriStr).append(")");
            if (activeProjectName != null && uriStr.contains(activeProjectName)) {
                sb.append(" [ACTIVE]");
            }
            sb.append("\n");
        }
        
        return sb.toString().trim();
    }

    /**
     * Finds and returns the active Sirius session, prioritizing the active project.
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

            // Prioritize the explicitly set active project
            if (activeProjectName != null) {
                for (Session s : sessions) {
                    if (s.getSessionResource().getURI().toString().contains(activeProjectName)) {
                        System.out.println("[JAVA] \u2705 Selected Active Session for: " + activeProjectName);
                        return s;
                    }
                }
                System.err.println("[JAVA] \u26a0\ufe0f Active project '" + activeProjectName + "' session not found! Falling back...");
            }

            // Fallback: return the first one found
            Session session = sessions.iterator().next();
            System.out.println("[JAVA] \u2705 Selected Fallback Session: " + session.getID());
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
        
        setActiveProjectName(projectName);
        return session;
    }

    /**
     * Closes a specific session by project name.
     */
    public static void closeSession(String projectName) throws Exception {
        Session session = getSessionForProject(projectName);
        if (session != null && session.isOpen()) {
            System.out.println("[JAVA] \ud83d\udcbe Saving session for project: " + projectName);
            session.save(new NullProgressMonitor());
            
            session.close(new NullProgressMonitor());
            System.out.println("[JAVA] \ud83d\uded1 Closed session for project: " + projectName);
            
            if (projectName.equals(activeProjectName)) {
                activeProjectName = null;
                System.out.println("[JAVA] \u2139\ufe0f Cleared active project name.");
            }
        } else {
            throw new Exception("Session for project '" + projectName + "' is not open or not found.");
        }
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
