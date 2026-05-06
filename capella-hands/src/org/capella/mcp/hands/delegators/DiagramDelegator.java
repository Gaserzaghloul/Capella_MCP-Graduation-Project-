package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.diagram.DiagramDescriptionResolver;
import org.capella.mcp.hands.diagram.LabDiagramBuilder;
import org.capella.mcp.hands.diagram.SabDiagramBuilder;
import org.capella.mcp.hands.diagram.PabDiagramBuilder;
import org.capella.mcp.hands.utils.DiagramHelper;
import org.capella.mcp.hands.utils.DiagramServices;
import org.capella.mcp.hands.utils.ExecutionHelper;
import org.capella.mcp.hands.utils.MetricsAccumulator;
import org.capella.mcp.hands.utils.ModelHelper;
import org.capella.mcp.hands.utils.SessionHelper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;
import org.eclipse.ui.PlatformUI;

/**
 * Thin coordinator for all diagram-related MCP tools.
 *
 * <p>Each public method validates preconditions, resolves the Sirius description
 * via {@link DiagramDescriptionResolver}, then delegates all population logic to
 * the appropriate Builder class ({@link LabDiagramBuilder}, {@link SabDiagramBuilder},
 * {@link PabDiagramBuilder}).</p>
 *
 * <p>No diagram-population logic lives here — this class is intentionally kept
 * short so that adding a new diagram type only requires a new Builder, not
 * changes to this file.</p>
 */
public class DiagramDelegator {

    // ── Refresh ───────────────────────────────────────────────────────────────

    /** Refreshes all open diagrams, auto-healing any PAB diagrams first. */
    public String refreshOpenDiagrams() {
        Session session = SessionHelper.getActiveSession();
        if (session == null) return "ERROR: No active session.";

        try {
            // Auto-heal PAB diagrams so they nest behaviours into nodes even if
            // the user created the PAB before all deployments were defined.
            for (org.eclipse.sirius.viewpoint.DRepresentation rep :
                    org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                        .getAllRepresentations(session)) {
                if (rep != null && rep.getName() != null && rep.getName().contains("PAB")) {
                    createPabDiagram(rep.getName(), "");
                }
            }
        } catch (Exception ignored) { }

        DiagramHelper.refreshAll(session);
        return "SUCCESS: Refresh triggered.";
    }

    // ── LAB ───────────────────────────────────────────────────────────────────

    /** Convenience overload — creates a LAB with automatic component discovery. */
    public String createLogicalArchitectureBlank(String diagramName) {
        return createLabDiagram(diagramName, "");
    }

    /** Creates (or re-populates) a Logical Architecture Blank diagram. */
    public String createLabDiagram(String diagramName, String targetComponentNames) {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.la.LogicalArchitecture la =
                        ModelHelper.findLogicalArchitecture(project);

                    DiagramDescriptionResolver.Result rd =
                        DiagramDescriptionResolver.resolveForLab(session, la);
                    if (rd.isError()) { result[0] = rd.error; return; }

                    result[0] = new LabDiagramBuilder(
                        session, la, rd.root, rd.description, diagramName, targetComponentNames
                    ).build();
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ── SAB ───────────────────────────────────────────────────────────────────

    /** Creates (or re-populates) a System Architecture Blank diagram. */
    public String createSabDiagram(String diagramName, String targetComponentName) {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa =
                        ModelHelper.findSystemAnalysis(project);

                    DiagramDescriptionResolver.Result rd =
                        DiagramDescriptionResolver.resolveForSab(session, sa, project);
                    if (rd.isError()) { result[0] = rd.error; return; }

                    result[0] = new SabDiagramBuilder(
                        session, sa, rd.root, rd.description, diagramName, targetComponentName
                    ).build();
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ── PAB ───────────────────────────────────────────────────────────────────

    /** Creates (or re-populates) a Physical Architecture Blank diagram. */
    public String createPabDiagram(String diagramName, String targetNodeNames) {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa =
                        ModelHelper.findPhysicalArchitecture(project);

                    DiagramDescriptionResolver.Result rd =
                        DiagramDescriptionResolver.resolveForPab(session, pa, project);
                    if (rd.isError()) { result[0] = rd.error; return; }

                    result[0] = new PabDiagramBuilder(
                        session, pa, rd.root, rd.description, diagramName, targetNodeNames
                    ).build();
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ── Generic diagram creation ───────────────────────────────────────────────

    /** Creates a bare diagram shell for any viewpoint/representation name. */
    public String createDiagram(String diagramName, String viewpointName, String representationName) {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    EObject targetRoot = resolveGenericRoot(project, viewpointName);

                    RepresentationDescription desc =
                        DiagramHelper.findDescription(session, targetRoot, representationName);
                    if (desc == null) {
                        SessionHelper.activateViewpoint(session, viewpointName);
                        desc = DiagramHelper.findDescription(session, targetRoot, representationName);
                    }
                    if (desc == null) {
                        result[0] = "ERROR: Could not find " + representationName + " description.";
                        return;
                    }

                    final RepresentationDescription finalDesc = desc;
                    final EObject finalRoot = targetRoot;
                    org.polarsys.capella.common.ef.ExecutionManagerRegistry.getInstance()
                        .getExecutionManager(session.getTransactionalEditingDomain())
                        .execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                            @Override public void run() {
                                DiagramHelper.createDiagram(session, finalRoot, finalDesc, diagramName);
                                try {
                                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                                } catch (Exception ignored) { }
                            }
                            @Override public boolean isReadOnly() { return false; }
                        });
                    result[0] = "SUCCESS: Created diagram '" + diagramName + "'";
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ── Refresh a named diagram ────────────────────────────────────────────────

    /** Forces a refresh of a specific diagram by name. */
    public String refreshDiagram(String diagramName) {
        try {
            Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.sirius.diagram.DDiagram diagram =
                        DiagramServices.getAbstractDDiagram(session, diagramName);
                    if (diagram == null) {
                        result[0] = "ERROR: Diagram '" + diagramName + "' not found.";
                        return;
                    }

                    // UNIVERSAL SMART REFRESH: If this is an ARCADIA blank diagram, 
                    // use the dedicated builders to perform an incremental update.
                    if (diagram.getDescription() != null) {
                        String descName = diagram.getDescription().getName();
                        if ("Logical Architecture Blank".equals(descName)) {
                            result[0] = createLabDiagram(diagramName, "");
                            return;
                        } else if ("System Architecture Blank".equals(descName)) {
                            result[0] = createSabDiagram(diagramName, "");
                            return;
                        } else if ("Physical Architecture Blank".equals(descName)) {
                            result[0] = createPabDiagram(diagramName, "");
                            return;
                        }
                    }

                    // Fallback for generic diagrams or simple refresh
                    org.polarsys.capella.common.ef.ExecutionManagerRegistry.getInstance()
                        .getExecutionManager(session.getTransactionalEditingDomain())
                        .execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                            @Override public void run() {
                                long t0 = System.nanoTime();
                                org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                                    .refresh(diagram, new NullProgressMonitor());
                                MetricsAccumulator.addRefreshNanos(System.nanoTime() - t0);
                                DiagramServices.visualizeExistingExchanges(session, diagramName);
                                try {
                                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                                } catch (Exception ignored) { }
                            }
                            @Override public boolean isReadOnly() { return false; }
                        });
                    result[0] = "SUCCESS: Refreshed diagram '" + diagramName + "'.";
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /** Returns the correct model root for a generic diagram creation request. */
    private EObject resolveGenericRoot(
            org.polarsys.capella.core.data.capellamodeller.Project project,
            String viewpointName) {
        if ("Logical Architecture".equals(viewpointName)) {
            return ModelHelper.getOrCreateLogicalPkg(ModelHelper.findLogicalArchitecture(project));
        }
        return ModelHelper.getOrCreatePhysicalPkg(ModelHelper.findPhysicalArchitecture(project));
    }
}
