package org.capella.mcp.hands.diagram;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.capella.mcp.hands.utils.DiagramServices;
import org.capella.mcp.hands.utils.ExecutionHelper;
import org.capella.mcp.hands.utils.ModelHelper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.diagram.DDiagramElement;
import org.eclipse.sirius.diagram.DNodeContainer;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;
import org.eclipse.ui.PlatformUI;

/**
 * Builds a System Architecture Blank (SAB) diagram.
 *
 * <p>Responsibility: given a resolved session, SystemAnalysis, and description
 * root, orchestrate the two-command Sirius transaction sequence that places the
 * root System, Actors, System Functions, and Functional Exchanges on the
 * canvas.</p>
 *
 * <p>Usage:
 * <pre>
 *   String result = new SabDiagramBuilder(session, sa, foundRoot, desc,
 *                                         diagramName, targetComponentName).build();
 * </pre>
 * </p>
 */
public final class SabDiagramBuilder {

    // ── Construction state ────────────────────────────────────────────────────

    private final Session session;
    private final org.polarsys.capella.core.data.ctx.SystemAnalysis sa;
    private final EObject foundRoot;
    private final RepresentationDescription desc;
    private final String diagramName;
    private final String targetComponentName;

    /** Single-element array used to pass results out of EMF commands. */
    private final String[] result = new String[1];

    // ── Constructor ───────────────────────────────────────────────────────────

    public SabDiagramBuilder(Session session,
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa,
            EObject foundRoot,
            RepresentationDescription desc,
            String diagramName,
            String targetComponentName) {
        this.session             = session;
        this.sa                  = sa;
        this.foundRoot           = foundRoot;
        this.desc                = desc;
        this.diagramName         = diagramName;
        this.targetComponentName = targetComponentName;
        this.result[0]           = "SUCCESS: Created SAB diagram '" + diagramName + "'.";
    }

    // ── Public entry point ────────────────────────────────────────────────────

    /**
     * Executes the full two-command sequence and returns a SUCCESS/ERROR string.
     */
    public String build() {
        org.polarsys.capella.common.ef.ExecutionManager em =
            org.polarsys.capella.common.ef.ExecutionManagerRegistry.getInstance()
                .getExecutionManager(session.getTransactionalEditingDomain());

        org.eclipse.sirius.diagram.DDiagram existing = DiagramServices.getAbstractDDiagram(session, diagramName);
        if (existing == null) {
            // Command 1: create blank diagram (triggers Sirius synchronisation)
            createBlankDiagram(em);
            // Let Sirius async callbacks settle (~1.2 s)
            pumpEventQueue(1200);
        } else {
            System.out.println("[JAVA] Diagram '" + diagramName + "' already exists. Editing existing diagram instead of creating a new one.");
        }

        // Command 2: populate all elements
        populateDiagram(em);

        // Open editor after both commits so GMF canonical policy creates notation
        openEditor();

        return result[0];
    }

    // ── Private steps ─────────────────────────────────────────────────────────

    /** Command 1 — creates the bare diagram shell in the session. */
    private void createBlankDiagram(org.polarsys.capella.common.ef.ExecutionManager em) {
        final EObject root = foundRoot;
        final RepresentationDescription finalDesc = desc;
        em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
            @Override public void run() {
                org.capella.mcp.hands.utils.DiagramHelper.createDiagram(session, root, finalDesc, diagramName);
            }
            @Override public boolean isReadOnly() { return false; }
        });
    }

    /** Pumps the SWT event queue for {@code ms} milliseconds. */
    private void pumpEventQueue(long ms) {
        long t0 = System.currentTimeMillis();
        while (System.currentTimeMillis() - t0 < ms) {
            if (!PlatformUI.getWorkbench().getDisplay().readAndDispatch()) {
                try { Thread.sleep(30); } catch (Exception ignored) { }
            }
        }
    }

    /**
     * Command 2 — adds the root System, all Actors, System Functions, and
     * Functional Exchanges to the diagram after sync settles.
     */
    private void populateDiagram(org.polarsys.capella.common.ef.ExecutionManager em) {
        em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
            @Override
            public void run() {
                try {
                    org.polarsys.capella.core.data.ctx.SystemComponent mainSystem =
                        (org.polarsys.capella.core.data.ctx.SystemComponent) sa.getSystem();
                    EObject parentSemantic = mainSystem.getRepresentingParts().isEmpty()
                            ? mainSystem : mainSystem.getRepresentingParts().get(0);

                    List<DDiagramElement> created = new ArrayList<>();
                    Map<EObject, DDiagramElement> specializedContainers = new HashMap<>();

                    placeRootSystem(parentSemantic, mainSystem, created, specializedContainers);
                    placeActors(created, specializedContainers);
                    placeFunctions(parentSemantic, created, specializedContainers);
                    finalizeExchanges();

                    if (!ExecutionHelper.isDeferSave()) {
                        session.save(new NullProgressMonitor());
                    }
                    result[0] = "SUCCESS: Created SAB diagram '" + diagramName
                            + "' with component '" + targetComponentName
                            + "'. Check elements: " + created.size();
                } catch (Exception e) {
                    System.err.println("[JAVA] \u274C ERROR in SAB diagram creation: " + e.getMessage());
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            }
            @Override public boolean isReadOnly() { return false; }
        });
    }

    // ── Element-placement helpers ─────────────────────────────────────────────

    /** Places the root System container on the canvas and registers it in the map. */
    private void placeRootSystem(EObject parentSemantic,
            org.polarsys.capella.core.data.ctx.SystemComponent mainSystem,
            List<DDiagramElement> out,
            Map<EObject, DDiagramElement> map) {
        DDiagramElement rootDE = DiagramServices.createContainer(session, diagramName, parentSemantic, "System System");
        if (rootDE != null) {
            out.add(rootDE);
            map.put(parentSemantic, rootDE);
            map.put(mainSystem, rootDE);
        }
    }

    /** Places all System Actors and registers them in the container map. */
    private void placeActors(List<DDiagramElement> out, Map<EObject, DDiagramElement> map) {
        org.polarsys.capella.core.data.ctx.SystemComponentPkg actorPkg =
            ModelHelper.getOrCreateSystemActorPkg(sa);
        for (EObject actorObj : actorPkg.eContents()) {
            if (!(actorObj instanceof org.polarsys.capella.core.data.ctx.SystemComponent)) continue;
            org.polarsys.capella.core.data.ctx.SystemComponent sc =
                (org.polarsys.capella.core.data.ctx.SystemComponent) actorObj;
            if (!sc.isActor()) continue;

            System.out.println("[JAVA] \uD83D\uDCE6 Visualizing Actor: " + sc.getName());
            EObject actorSemantic = sc.getRepresentingParts().isEmpty()
                    ? sc : sc.getRepresentingParts().get(0);

            DDiagramElement actorDE = DiagramServices.createContainer(session, diagramName, actorSemantic, "System Actors");
            if (actorDE == null) actorDE = DiagramServices.createContainer(session, diagramName, actorSemantic, "CA Actor");
            if (actorDE == null) actorDE = DiagramServices.createContainer(session, diagramName, actorSemantic, "Actor");

            if (actorDE != null) {
                out.add(actorDE);
                map.put(sc, actorDE);
                map.put(actorSemantic, actorDE);
            }
        }
    }

    /**
     * Places all System Functions (non-Root) on the canvas, nesting them inside
     * the correct System or Actor container based on allocation.
     */
    private void placeFunctions(EObject defaultParentSemantic,
            List<DDiagramElement> out,
            Map<EObject, DDiagramElement> map) {
        TreeIterator<EObject> it = sa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (!(obj instanceof org.polarsys.capella.core.data.fa.AbstractFunction)) continue;
            org.polarsys.capella.core.data.fa.AbstractFunction f =
                (org.polarsys.capella.core.data.fa.AbstractFunction) obj;
            if (f.getName() == null || f.getName().contains("Root")) continue;

            EObject parentForFunc = resolveParentForFunction(f, defaultParentSemantic);

            DDiagramElement parentDE = map.get(parentForFunc);
            DDiagramElement de;
            if (parentDE instanceof DNodeContainer) {
                de = DiagramServices.createNodeNestedInContainer(session, diagramName,
                        (DNodeContainer) parentDE, f, "CA System Function");
            } else {
                de = DiagramServices.createNodeNested(session, diagramName,
                        parentForFunc, f, "CA System Function");
            }
            if (de != null) out.add(de);
        }
    }

    /**
     * Returns the semantic parent for a function by checking whether it is
     * allocated to an Actor. Falls back to the main System semantic.
     */
    private EObject resolveParentForFunction(
            org.polarsys.capella.core.data.fa.AbstractFunction f,
            EObject defaultParentSemantic) {
        if (!f.getComponentFunctionalAllocations().isEmpty() || !f.getAllocationBlocks().isEmpty()) {
            for (org.polarsys.capella.core.data.fa.AbstractFunctionalBlock block : f.getAllocationBlocks()) {
                if (block instanceof org.polarsys.capella.core.data.ctx.SystemComponent
                        && ((org.polarsys.capella.core.data.ctx.SystemComponent) block).isActor()) {
                    org.polarsys.capella.core.data.ctx.SystemComponent actor =
                        (org.polarsys.capella.core.data.ctx.SystemComponent) block;
                    return actor.getRepresentingParts().isEmpty()
                            ? actor : actor.getRepresentingParts().get(0);
                }
            }
        }
        return defaultParentSemantic;
    }

    /** Final refresh pass and exchange visualisation. */
    private void finalizeExchanges() {
        System.out.println("[JAVA] \uD83D\uDD04 Refreshing to sync ports...");
        DiagramServices.forceRefreshDiagram(session, diagramName);
        System.out.println("[JAVA] \uD83D\uDD17 Visualizing existing exchanges...");
        DiagramServices.visualizeExistingExchanges(session, diagramName);
        System.out.println("[JAVA] \uD83D\uDD04 Final routing refresh...");
        DiagramServices.forceRefreshDiagram(session, diagramName);
    }

    /** Opens the diagram editor after the EMF commands have committed. */
    private void openEditor() {
        if (result[0] != null && result[0].startsWith("SUCCESS")) {
            org.eclipse.sirius.diagram.DDiagram sabDiagram =
                DiagramServices.getAbstractDDiagram(session, diagramName);
            if (sabDiagram != null) {
                org.eclipse.sirius.ui.business.api.dialect.DialectUIManager.INSTANCE
                    .openEditor(session, sabDiagram, new NullProgressMonitor());
            }
        }
    }
}
