package org.capella.mcp.hands.diagram;

import org.capella.mcp.hands.utils.DiagramHelper;
import org.capella.mcp.hands.utils.ModelHelper;
import org.capella.mcp.hands.utils.SessionHelper;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;

/**
 * Resolves the Sirius {@link RepresentationDescription} for SAB, LAB, and PAB
 * diagrams by trying multiple root objects and activating viewpoints as needed.
 *
 * <p>This class centralises the "try-4-fallback-roots" logic that was previously
 * copy-pasted inside each {@code createXxxDiagram} method.</p>
 */
public final class DiagramDescriptionResolver {

    private DiagramDescriptionResolver() {
        // Utility class — no instances.
    }

    // ── Public result type ────────────────────────────────────────────────────

    /**
     * Immutable result returned by every {@code resolveXxx} method.
     * If {@link #error} is non-null, the resolution failed and the caller must
     * propagate the error string. Otherwise {@link #root} and {@link #description}
     * are both non-null.
     */
    public static final class Result {
        public final EObject root;
        public final RepresentationDescription description;
        /** Non-null only when resolution failed; contains the ERROR: message. */
        public final String error;

        private Result(EObject root, RepresentationDescription description, String error) {
            this.root        = root;
            this.description = description;
            this.error       = error;
        }

        public boolean isError() {
            return error != null;
        }
    }

    // ── Public factory methods ─────────────────────────────────────────────────

    /**
     * Resolves the "Logical Architecture Blank" description for the given session.
     */
    public static Result resolveForLab(Session session,
            org.polarsys.capella.core.data.la.LogicalArchitecture la) {
        if (la == null) {
            return error("ERROR: Logical Architecture layer not found.");
        }
        EObject engineeringRoot = la.eContainer();

        System.out.println("[JAVA] \uD83D\uDD0D Attempting to find LAB description...");
        RepresentationDescription desc = DiagramHelper.findDescription(session, la, "Logical Architecture Blank");
        EObject foundRoot = la;

        if (desc == null && engineeringRoot != null) {
            System.out.println("[JAVA]   - Trying SystemEngineering root instead...");
            foundRoot = engineeringRoot;
            desc = DiagramHelper.findDescription(session, engineeringRoot, "Logical Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA]   - Trying LogicalComponentPkg root instead...");
            foundRoot = ModelHelper.getOrCreateLogicalPkg(la);
            desc = DiagramHelper.findDescription(session, foundRoot, "Logical Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA] \uD83D\uDD04 Activating Logical Architecture viewpoint and RETRYING...");
            foundRoot = la;
            SessionHelper.activateViewpoint(session, "Logical Architecture");
            desc = DiagramHelper.findDescription(session, la, "Logical Architecture Blank");
        }

        if (desc == null) {
            return error("ERROR: Could not find 'Logical Architecture Blank' description.");
        }
        return success(foundRoot, desc);
    }

    /**
     * Resolves the "System Architecture Blank" description for the given session.
     */
    public static Result resolveForSab(Session session,
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa,
            org.polarsys.capella.core.data.capellamodeller.Project project) {
        if (sa == null) {
            return error("ERROR: System Analysis layer not found.");
        }
        EObject engineeringRoot = sa.eContainer();

        System.out.println("[JAVA] \uD83D\uDD0D Attempting to find SAB description...");
        RepresentationDescription desc = DiagramHelper.findDescription(session, sa, "System Architecture Blank");
        EObject foundRoot = sa;

        if (desc == null && engineeringRoot != null) {
            System.out.println("[JAVA]   - Trying SystemEngineering root instead...");
            foundRoot = engineeringRoot;
            desc = DiagramHelper.findDescription(session, engineeringRoot, "System Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA]   - Trying Project root instead...");
            foundRoot = project;
            desc = DiagramHelper.findDescription(session, project, "System Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA]   - Trying SystemComponentPkg root instead...");
            foundRoot = ModelHelper.getOrCreateSystemComponentPkg(sa);
            desc = DiagramHelper.findDescription(session, foundRoot, "System Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA] \uD83D\uDD04 Activating System Analysis viewpoint and RETRYING...");
            foundRoot = sa;
            SessionHelper.activateViewpoint(session, "System Analysis");
            desc = DiagramHelper.findDescription(session, sa, "System Architecture Blank");
        }

        if (desc == null) {
            return error("ERROR: Could not find 'System Architecture Blank' description.");
        }
        return success(foundRoot, desc);
    }

    /**
     * Resolves the "Physical Architecture Blank" description for the given session.
     */
    public static Result resolveForPab(Session session,
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa,
            org.polarsys.capella.core.data.capellamodeller.Project project) {
        if (pa == null) {
            return error("ERROR: Physical Architecture layer not found.");
        }
        EObject engineeringRoot = pa.eContainer();

        System.out.println("[JAVA] \uD83D\uDD0D Attempting to find PAB description...");
        RepresentationDescription desc = DiagramHelper.findDescription(session, pa, "Physical Architecture Blank");
        EObject foundRoot = pa;

        if (desc == null && engineeringRoot != null) {
            System.out.println("[JAVA]   - Trying SystemEngineering root instead...");
            foundRoot = engineeringRoot;
            desc = DiagramHelper.findDescription(session, engineeringRoot, "Physical Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA]   - Trying Project root instead...");
            foundRoot = project;
            desc = DiagramHelper.findDescription(session, project, "Physical Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA]   - Trying PhysicalComponentPkg root instead...");
            foundRoot = ModelHelper.getOrCreatePhysicalPkg(pa);
            desc = DiagramHelper.findDescription(session, foundRoot, "Physical Architecture Blank");
        }

        if (desc == null) {
            System.out.println("[JAVA] \uD83D\uDD04 Activating Physical Architecture viewpoint and RETRYING...");
            foundRoot = pa;
            SessionHelper.activateViewpoint(session, "Physical Architecture");
            desc = DiagramHelper.findDescription(session, pa, "Physical Architecture Blank");
            if (desc == null) {
                foundRoot = engineeringRoot;
                desc = DiagramHelper.findDescription(session, engineeringRoot, "Physical Architecture Blank");
            }
            if (desc == null) {
                foundRoot = project;
                desc = DiagramHelper.findDescription(session, project, "Physical Architecture Blank");
            }
        }

        if (desc == null) {
            return error("ERROR: Could not find PAB description in any viewpoint.");
        }
        System.out.println("[JAVA] \u2705 Found PAB description: " + desc.getName());
        return success(foundRoot, desc);
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private static Result success(EObject root, RepresentationDescription desc) {
        return new Result(root, desc, null);
    }

    private static Result error(String message) {
        return new Result(null, null, message);
    }
}
