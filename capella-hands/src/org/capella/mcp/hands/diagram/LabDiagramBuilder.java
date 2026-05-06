package org.capella.mcp.hands.diagram;

import java.util.ArrayList;
import java.util.List;

import org.capella.mcp.hands.utils.DiagramServices;
import org.capella.mcp.hands.utils.ExecutionHelper;
import org.capella.mcp.hands.utils.MetricsAccumulator;
import org.capella.mcp.hands.utils.ModelHelper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.diagram.DDiagramElement;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;
import org.eclipse.ui.PlatformUI;

/**
 * Builds (or re-populates) a Logical Architecture Blank (LAB) diagram.
 *
 * <p>Responsibility: given a resolved session, LogicalArchitecture, and
 * description root, orchestrate the two-command Sirius transaction sequence
 * that places the root system, actors, sub-components, and functions on the
 * canvas.</p>
 *
 * <p>Usage:
 * <pre>
 *   String result = new LabDiagramBuilder(session, la, foundRoot, desc,
 *                                         diagramName, targetComponentNames).build();
 * </pre>
 * </p>
 */
public final class LabDiagramBuilder {

    // ── Construction state ────────────────────────────────────────────────────

    private final Session session;
    private final org.polarsys.capella.core.data.la.LogicalArchitecture la;
    private final EObject foundRoot;
    private final RepresentationDescription desc;
    private final String diagramName;
    private final String targetComponentNames;

    /** Single-element array used to pass results out of EMF commands. */
    private final String[] result = new String[1];

    // ── Constructor ───────────────────────────────────────────────────────────

    public LabDiagramBuilder(Session session,
            org.polarsys.capella.core.data.la.LogicalArchitecture la,
            EObject foundRoot,
            RepresentationDescription desc,
            String diagramName,
            String targetComponentNames) {
        this.session              = session;
        this.la                   = la;
        this.foundRoot            = foundRoot;
        this.desc                 = desc;
        this.diagramName          = diagramName;
        this.targetComponentNames = targetComponentNames;
        this.result[0]            = "SUCCESS: Created LAB diagram '" + diagramName + "'.";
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

        // Command 2: populate all elements (after sync settles)
        populateDiagram(em);

        // Final refresh inside a write transaction
        finalizeAndOpen();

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
     * Command 2 — adds all Logical Components, Actors, and Functions to the
     * diagram after Sirius synchronisation has settled.
     */
    private void populateDiagram(org.polarsys.capella.common.ef.ExecutionManager em) {
        em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
            @Override
            public void run() {
                try {
                    org.polarsys.capella.core.data.la.LogicalComponent mainLC = findRootComponent();
                    if (mainLC == null) {
                        result[0] = "ERROR: Root Logical Component (Logical System) not found.";
                        return;
                    }

                    EObject rootSemantic = mainLC.getRepresentingParts().isEmpty()
                            ? mainLC : mainLC.getRepresentingParts().get(0);

                    List<DDiagramElement> created = new ArrayList<>();

                    placeRootSystem(rootSemantic, created);
                    placeActors(created);

                    List<String> names = resolveComponentNames(mainLC);
                    placeComponents(names, rootSemantic, created);
                    placeFallbackFunctions(rootSemantic, created);

                    forceVisibility(created);

                    DiagramServices.forceRefreshDiagram(session, diagramName);
                    DiagramServices.visualizeExistingExchanges(session, diagramName);
                    DiagramServices.forceRefreshDiagram(session, diagramName);

                    if (!ExecutionHelper.isDeferSave()) {
                        session.save(new NullProgressMonitor());
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            }
            @Override public boolean isReadOnly() { return false; }
        });
    }

    // ── Element-placement helpers (called from inside Command 2) ──────────────

    /**
     * Walks the LA layer to find the root Logical Component (the "Logical System").
     * This is identified as a non-actor component whose direct container is NOT
     * another LogicalComponent.
     */
    private org.polarsys.capella.core.data.la.LogicalComponent findRootComponent() {
        TreeIterator<EObject> it = la.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.la.LogicalComponent) {
                org.polarsys.capella.core.data.la.LogicalComponent lc =
                    (org.polarsys.capella.core.data.la.LogicalComponent) obj;
                if (!lc.isActor() &&
                    !(lc.eContainer() instanceof org.polarsys.capella.core.data.la.LogicalComponent)) {
                    return lc;
                }
            }
        }
        return null;
    }

    /** Places the root Logical System container on the canvas. */
    private void placeRootSystem(EObject rootSemantic, List<DDiagramElement> out) {
        DDiagramElement de = DiagramServices.createContainer(session, diagramName, rootSemantic, "Logical System");
        if (de == null) de = DiagramServices.createContainer(session, diagramName, rootSemantic, "LAB Logical System");
        if (de == null) de = DiagramServices.createContainer(session, diagramName, rootSemantic, "Logical Component");
        if (de == null) de = DiagramServices.createContainer(session, diagramName, rootSemantic, "LAB Logical Component");
        if (de != null) out.add(de);
    }

    /** Places all Logical Actors and their allocated functions on the canvas. */
    private void placeActors(List<DDiagramElement> out) {
        TreeIterator<EObject> it = la.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (!(obj instanceof org.polarsys.capella.core.data.la.LogicalComponent)) continue;
            org.polarsys.capella.core.data.la.LogicalComponent lc =
                (org.polarsys.capella.core.data.la.LogicalComponent) obj;
            if (!lc.isActor()) continue;

            System.out.println("[JAVA] \uD83D\uDCE6 Visualizing Logical Actor: " + lc.getName());
            EObject actorSemantic = lc.getRepresentingParts().isEmpty()
                    ? lc : lc.getRepresentingParts().get(0);

            DDiagramElement actorDE = DiagramServices.createContainer(session, diagramName, actorSemantic, "LAB Logical Actor");
            if (actorDE == null) actorDE = DiagramServices.createContainer(session, diagramName, actorSemantic, "Logical Actor");
            if (actorDE == null) actorDE = DiagramServices.createContainer(session, diagramName, actorSemantic, "LAB Logical Component");

            if (actorDE != null) {
                out.add(actorDE);
                // Nest actor's allocated functions inside
                for (org.polarsys.capella.core.data.fa.AbstractFunction func : lc.getAllocatedFunctions()) {
                    DDiagramElement funcDE = DiagramServices.createNodeNested(session, diagramName, actorSemantic, func, "LAB Logical Function");
                    if (funcDE == null) funcDE = DiagramServices.createNodeNested(session, diagramName, actorSemantic, func, "Logical Function");
                    if (funcDE != null) out.add(funcDE);
                }
            }
        }
    }

    /**
     * Returns the list of component names to render. If {@code targetComponentNames}
     * was provided, parses it; otherwise auto-discovers all non-actor, non-root
     * LogicalComponents from the model.
     */
    private List<String> resolveComponentNames(org.polarsys.capella.core.data.la.LogicalComponent mainLC) {
        List<String> names = new ArrayList<>();
        if (targetComponentNames != null && !targetComponentNames.trim().isEmpty()) {
            for (String raw : targetComponentNames.split(",")) {
                if (!raw.trim().isEmpty()) names.add(raw.trim());
            }
        } else {
            // AUTOMATIC: discover all sub-components in the model
            TreeIterator<EObject> it = la.eAllContents();
            while (it.hasNext()) {
                EObject obj = it.next();
                if (obj instanceof org.polarsys.capella.core.data.la.LogicalComponent) {
                    org.polarsys.capella.core.data.la.LogicalComponent lc =
                        (org.polarsys.capella.core.data.la.LogicalComponent) obj;
                    if (!lc.isActor() && lc != mainLC && lc.getName() != null) {
                        names.add(lc.getName());
                    }
                }
            }
        }
        return names;
    }

    /** Places each named Logical Component (and its allocated functions) on the canvas. */
    private void placeComponents(List<String> names, EObject rootSemantic, List<DDiagramElement> out) {
        for (String compName : names) {
            org.polarsys.capella.core.data.la.LogicalComponent target =
                ModelHelper.findLogicalComponentByName(la, compName);
            if (target == null) continue;

            org.polarsys.capella.core.data.cs.Part part =
                target.getRepresentingParts().isEmpty() ? null : target.getRepresentingParts().get(0);

            DDiagramElement targetDE = createComponentContainer(rootSemantic, target, part);

            if (targetDE != null) {
                out.add(targetDE);
                EObject funcParent = (part != null) ? part : target;
                nestAllocatedFunctions(target, funcParent, out);
            }
        }
    }

    /** Creates the Sirius container for a single Logical Component. */
    private DDiagramElement createComponentContainer(EObject rootSemantic,
            org.polarsys.capella.core.data.la.LogicalComponent lc,
            org.polarsys.capella.core.data.cs.Part part) {
        DDiagramElement de = null;
        if (part != null) {
            de = DiagramServices.createContainerNested(session, diagramName, rootSemantic, part, "LAB Logical Component");
            if (de == null) de = DiagramServices.createContainerNested(session, diagramName, rootSemantic, part, "Logical Component");
        } else {
            de = DiagramServices.createContainerNested(session, diagramName, rootSemantic, lc, "LAB Logical Component");
            if (de == null) de = DiagramServices.createContainerNested(session, diagramName, rootSemantic, lc, "Logical Component");
        }
        return de;
    }

    /** Nests the functions allocated to {@code lc} inside {@code funcParent}. */
    private void nestAllocatedFunctions(org.polarsys.capella.core.data.la.LogicalComponent lc,
            EObject funcParent, List<DDiagramElement> out) {
        for (org.polarsys.capella.core.data.fa.AbstractFunction func : lc.getAllocatedFunctions()) {
            DDiagramElement de = DiagramServices.createNodeNested(session, diagramName, funcParent, func, "LAB Logical Function");
            if (de == null) de = DiagramServices.createNodeNested(session, diagramName, funcParent, func, "Logical Function");
            if (de != null) out.add(de);
        }
    }

    /**
     * Fallback: places any top-level LogicalFunction that has no allocation
     * directly inside the root Logical System box.
     */
    private void placeFallbackFunctions(EObject rootSemantic, List<DDiagramElement> out) {
        TreeIterator<EObject> it = la.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (!(obj instanceof org.polarsys.capella.core.data.la.LogicalFunction)) continue;
            org.polarsys.capella.core.data.la.LogicalFunction lf =
                (org.polarsys.capella.core.data.la.LogicalFunction) obj;
            if (lf.getName() == null || lf.getName().contains("Root")) continue;

            boolean isAllocated = false;
            for (org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation a :
                    lf.getComponentFunctionalAllocations()) {
                if (a.getSourceElement() != null) { isAllocated = true; break; }
            }

            if (!isAllocated) {
                DDiagramElement de = DiagramServices.createNodeNested(session, diagramName, rootSemantic, lf, "LAB Logical Function");
                if (de == null) de = DiagramServices.createNodeNested(session, diagramName, rootSemantic, lf, "Logical Function");
                if (de != null) out.add(de);
            }
        }
    }

    /** Ensures every created element is visible. */
    private void forceVisibility(List<DDiagramElement> elements) {
        for (DDiagramElement de : elements) {
            if (de != null) de.setVisible(true);
        }
    }

    /**
     * Runs a final DialectManager refresh inside a write transaction and opens
     * the diagram editor.
     */
    private void finalizeAndOpen() {
        org.eclipse.sirius.diagram.DDiagram labDiagram =
            DiagramServices.getAbstractDDiagram(session, diagramName);
        if (labDiagram != null && result[0] != null && result[0].startsWith("SUCCESS")) {
            org.eclipse.emf.transaction.TransactionalEditingDomain domain2 =
                session.getTransactionalEditingDomain();
            domain2.getCommandStack().execute(
                new org.eclipse.emf.transaction.RecordingCommand(domain2, "Refresh Diagram") {
                    @Override
                    protected void doExecute() {
                        long t0 = System.nanoTime();
                        org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                            .refresh(labDiagram, new NullProgressMonitor());
                        MetricsAccumulator.addRefreshNanos(System.nanoTime() - t0);
                    }
                });
            org.eclipse.sirius.ui.business.api.dialect.DialectUIManager.INSTANCE
                .openEditor(session, labDiagram, new NullProgressMonitor());
        }
    }
}
