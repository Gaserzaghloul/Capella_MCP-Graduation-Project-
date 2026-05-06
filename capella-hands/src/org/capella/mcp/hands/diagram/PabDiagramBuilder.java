package org.capella.mcp.hands.diagram;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.capella.mcp.hands.utils.DiagramServices;
import org.capella.mcp.hands.utils.ExecutionHelper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.diagram.DDiagram;
import org.eclipse.sirius.diagram.DDiagramElement;
import org.eclipse.sirius.diagram.DNodeContainer;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;
import org.eclipse.ui.PlatformUI;

/**
 * Builds (or re-populates) a Physical Architecture Blank (PAB) diagram.
 *
 * <p>Responsibility: given a resolved session, PhysicalArchitecture, and
 * description root, orchestrate the two-command Sirius transaction sequence
 * that places Node PCs, deploys Behaviour PCs inside them, and nests Physical
 * Functions inside their allocated components.</p>
 *
 * <p>This builder is idempotent — if the diagram already exists it repopulates
 * it in-place rather than creating a duplicate.</p>
 *
 * <p>Usage:
 * <pre>
 *   String result = new PabDiagramBuilder(session, pa, foundRoot, desc,
 *                                         diagramName, targetNodeNames).build();
 * </pre>
 * </p>
 */
public final class PabDiagramBuilder {

    // ── Construction state ────────────────────────────────────────────────────

    private final Session session;
    private final org.polarsys.capella.core.data.pa.PhysicalArchitecture pa;
    private final EObject foundRoot;
    private final RepresentationDescription desc;
    private final String diagramName;

    /** Single-element array used to pass results out of EMF commands. */
    private final String[] result = new String[1];

    // ── Constructor ───────────────────────────────────────────────────────────

    public PabDiagramBuilder(Session session,
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa,
            EObject foundRoot,
            RepresentationDescription desc,
            String diagramName,
            @SuppressWarnings("unused") String targetNodeNames) {
        this.session   = session;
        this.pa        = pa;
        this.foundRoot = foundRoot;
        this.desc      = desc;
        this.diagramName = diagramName;
        this.result[0] = "SUCCESS: Created PAB diagram '" + diagramName + "'.";
    }

    // ── Public entry point ────────────────────────────────────────────────────

    /**
     * Executes the full two-command sequence and returns a SUCCESS/ERROR string.
     */
    public String build() {
        org.polarsys.capella.common.ef.ExecutionManager em =
            org.polarsys.capella.common.ef.ExecutionManagerRegistry.getInstance()
                .getExecutionManager(session.getTransactionalEditingDomain());

        // Check whether diagram already exists (idempotency)
        DDiagram existingPab = DiagramServices.getAbstractDDiagram(session, diagramName);
        boolean diagramAlreadyExists = (existingPab != null);

        org.eclipse.sirius.diagram.DDiagram existing = DiagramServices.getAbstractDDiagram(session, diagramName);
        if (existing == null) {
            // Command 1: create blank diagram (triggers Sirius synchronisation)
            createBlankDiagram(em);
            // Let Sirius async callbacks settle (~1.2 s)
            pumpEventQueue(1200);
        } else {
            System.out.println("[JAVA] Diagram '" + diagramName + "' already exists. Editing existing diagram instead of creating a new one.");
        }

        // Command 2: populate / sync all elements
        populateDiagram(em, diagramAlreadyExists);

        // Open the diagram editor (NO final DialectManager.refresh — it undoes manual nesting)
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
     * Command 2 — populates the PAB diagram with Node PCs, Behaviour PCs
     * (deployed inside Nodes), and Physical Functions (nested in Behaviour PCs).
     */
    private void populateDiagram(org.polarsys.capella.common.ef.ExecutionManager em,
            boolean diagramAlreadyExists) {
        em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
            @Override
            public void run() {
                try {
                    DDiagram diagram = DiagramServices.getAbstractDDiagram(session, diagramName);
                    if (diagram == null) {
                        result[0] = "ERROR: PAB diagram not found after creation.";
                        return;
                    }

                    List<DDiagramElement> created = new ArrayList<>();
                    // semantic → DNodeContainer placed on diagram
                    Map<EObject, DNodeContainer> containerMap = new HashMap<>();

                    // Collect all PCs by nature
                    List<org.polarsys.capella.core.data.pa.PhysicalComponent> nodePCs    = new ArrayList<>();
                    List<org.polarsys.capella.core.data.pa.PhysicalComponent> behaviorPCs = new ArrayList<>();
                    collectPhysicalComponents(nodePCs, behaviorPCs);

                    logDiagramStats(diagram, nodePCs, behaviorPCs);

                    placeNodePCs(diagram, nodePCs, created, containerMap);
                    placeBehaviorPCs(diagram, behaviorPCs, created, containerMap);
                    placePhysicalFunctions(diagram, created, containerMap);

                    forceVisibility(created);

                    DiagramServices.forceRefreshDiagram(session, diagramName);
                    DiagramServices.visualizeExistingExchanges(session, diagramName);
                    DiagramServices.forceRefreshDiagram(session, diagramName);

                    if (!ExecutionHelper.isDeferSave()) {
                        session.save(new NullProgressMonitor());
                    }
                    result[0] = "SUCCESS: " + (diagramAlreadyExists ? "Updated" : "Created")
                            + " PAB diagram '" + diagramName + "'.";
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            }
            @Override public boolean isReadOnly() { return false; }
        });
    }

    // ── Collection helpers ────────────────────────────────────────────────────

    /** Splits all PhysicalComponents in the PA layer into Node and Behaviour lists. */
    private void collectPhysicalComponents(
            List<org.polarsys.capella.core.data.pa.PhysicalComponent> nodePCs,
            List<org.polarsys.capella.core.data.pa.PhysicalComponent> behaviorPCs) {
        TreeIterator<EObject> it = pa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (!(obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent)) continue;
            org.polarsys.capella.core.data.pa.PhysicalComponent pc =
                (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
            if (pc.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE) {
                nodePCs.add(pc);
            } else if (pc.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR) {
                behaviorPCs.add(pc);
            }
        }
    }

    // ── Placement helpers ─────────────────────────────────────────────────────

    /** Finds or creates a container for each Node PC and registers it in {@code containerMap}. */
    private void placeNodePCs(DDiagram diagram,
            List<org.polarsys.capella.core.data.pa.PhysicalComponent> nodePCs,
            List<DDiagramElement> created,
            Map<EObject, DNodeContainer> containerMap) {
        for (org.polarsys.capella.core.data.pa.PhysicalComponent nodePC : nodePCs) {
            if (nodePC.getRepresentingParts().isEmpty()) continue;
            org.polarsys.capella.core.data.cs.Part part = nodePC.getRepresentingParts().get(0);

            DDiagramElement existingDE = findExistingElement(diagram, part, nodePC);

            if (existingDE instanceof DNodeContainer) {
                DNodeContainer dnc = (DNodeContainer) existingDE;
                containerMap.put(part,   dnc);
                containerMap.put(nodePC, dnc);
                created.add(dnc);
                System.out.println("[JAVA] PAB: \u2705 Found EXISTING Node PC '"
                        + nodePC.getName() + "' on diagram");
            } else {
                DNodeContainer de = DiagramServices.createContainerNested(
                        session, diagramName, null, part, "PAB_PC");
                if (de != null) {
                    containerMap.put(part,   de);
                    containerMap.put(nodePC, de);
                    created.add(de);
                    System.out.println("[JAVA] PAB: Created Node PC '" + nodePC.getName() + "'");
                }
            }
        }
    }

    /**
     * For each Behaviour PC, finds its parent Node PC (via 4 strategies) and
     * places/moves the Behaviour PC into the parent's container on the diagram.
     */
    private void placeBehaviorPCs(DDiagram diagram,
            List<org.polarsys.capella.core.data.pa.PhysicalComponent> behaviorPCs,
            List<DDiagramElement> created,
            Map<EObject, DNodeContainer> containerMap) {
        for (org.polarsys.capella.core.data.pa.PhysicalComponent behaviorPC : behaviorPCs) {
            if (behaviorPC.getRepresentingParts().isEmpty()) continue;
            org.polarsys.capella.core.data.cs.Part part = behaviorPC.getRepresentingParts().get(0);

            org.polarsys.capella.core.data.pa.PhysicalComponent parentNodePC =
                findParentNodePC(behaviorPC, part);

            System.out.println("[JAVA] PAB: Behavior PC '" + behaviorPC.getName()
                    + "' -> parentNodePC: " + (parentNodePC != null ? parentNodePC.getName() : "NULL"));

            DNodeContainer parentContainer = resolveParentContainer(parentNodePC, containerMap);
            DDiagramElement existingDE     = findExistingElement(diagram, part, behaviorPC);

            DDiagramElement de = deployBehaviorPC(diagram, existingDE, parentContainer, part, behaviorPC);
            if (de != null) {
                created.add(de);
                if (de instanceof DNodeContainer) {
                    containerMap.put(part,      (DNodeContainer) de);
                    containerMap.put(behaviorPC, (DNodeContainer) de);
                }
            }
        }
    }

    /**
     * For each Physical Component that owns a functional allocation, places the
     * Physical Function inside the correct container on the diagram.
     */
    private void placePhysicalFunctions(DDiagram diagram,
            List<DDiagramElement> created,
            Map<EObject, DNodeContainer> containerMap) {
        TreeIterator<EObject> it = pa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (!(obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent)) continue;
            org.polarsys.capella.core.data.pa.PhysicalComponent pc =
                (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;

            for (org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc :
                    pc.getOwnedFunctionalAllocation()) {
                if (!(alloc.getTargetElement() instanceof org.polarsys.capella.core.data.pa.PhysicalFunction)) continue;
                org.polarsys.capella.core.data.pa.PhysicalFunction pf =
                    (org.polarsys.capella.core.data.pa.PhysicalFunction) alloc.getTargetElement();

                DNodeContainer pcContainer = resolveParentContainer(pc, containerMap);

                DDiagramElement existingFuncDE =
                    DiagramServices.findDiagramElementRecursive(diagram.getOwnedDiagramElements(), pf);

                DDiagramElement de = placeSingleFunction(diagram, pf, pc, pcContainer, existingFuncDE);
                if (de != null) {
                    created.add(de);
                    System.out.println("[JAVA] PAB: Function '" + pf.getName()
                            + "' placed in '" + pc.getName() + "'");
                }
            }
        }
    }

    // ── Deployment strategies ─────────────────────────────────────────────────

    /**
     * Finds the parent Node PC for {@code behaviorPC} using 4 strategies:
     * (1) physical ownership, (2) Part.deployingLinks,
     * (3) PA.ownedDeployments, (4) full model-tree scan.
     */
    private org.polarsys.capella.core.data.pa.PhysicalComponent findParentNodePC(
            org.polarsys.capella.core.data.pa.PhysicalComponent behaviorPC,
            org.polarsys.capella.core.data.cs.Part part) {
        // Strategy 1: containment hierarchy
        if (behaviorPC.eContainer() instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
            org.polarsys.capella.core.data.pa.PhysicalComponent parentPC =
                (org.polarsys.capella.core.data.pa.PhysicalComponent) behaviorPC.eContainer();
            if (parentPC.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE) {
                System.out.println("[JAVA] PAB: Found parent via ownership: " + parentPC.getName());
                return parentPC;
            }
        }

        // Strategy 2: Part.deployingLinks
        for (org.polarsys.capella.core.data.cs.AbstractDeploymentLink link : part.getDeployingLinks()) {
            if (link == null || link.getLocation() == null) continue;
            EObject location = link.getLocation();
            if (location instanceof org.polarsys.capella.core.data.cs.Part) {
                EObject type = ((org.polarsys.capella.core.data.cs.Part) location).getAbstractType();
                if (type instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                    System.out.println("[JAVA] PAB: Found parent via Part deployingLinks: "
                            + ((org.polarsys.capella.core.data.pa.PhysicalComponent) type).getName());
                    return (org.polarsys.capella.core.data.pa.PhysicalComponent) type;
                }
            }
            break;
        }

        // Strategy 3: PA.ownedDeployments
        for (org.polarsys.capella.core.data.cs.AbstractDeploymentLink link : pa.getOwnedDeployments()) {
            if (!(link instanceof org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink)) continue;
            org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink dl =
                (org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink) link;
            if (dl.getDeployedElement() != part && dl.getDeployedElement() != behaviorPC) continue;
            EObject location = dl.getLocation();
            if (location instanceof org.polarsys.capella.core.data.cs.Part) {
                EObject type = ((org.polarsys.capella.core.data.cs.Part) location).getAbstractType();
                if (type instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                    System.out.println("[JAVA] PAB: Found parent via PA deployment: "
                            + ((org.polarsys.capella.core.data.pa.PhysicalComponent) type).getName());
                    return (org.polarsys.capella.core.data.pa.PhysicalComponent) type;
                }
            }
            break;
        }

        // Strategy 4: Full model-tree scan
        TreeIterator<EObject> deployIt = pa.eAllContents();
        while (deployIt.hasNext()) {
            EObject dObj = deployIt.next();
            if (!(dObj instanceof org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink)) continue;
            org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink dl =
                (org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink) dObj;
            if (dl.getDeployedElement() != part && dl.getDeployedElement() != behaviorPC) continue;
            EObject location = dl.getLocation();
            if (location instanceof org.polarsys.capella.core.data.cs.Part) {
                EObject type = ((org.polarsys.capella.core.data.cs.Part) location).getAbstractType();
                if (type instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                    System.out.println("[JAVA] PAB: Found parent via model tree scan: "
                            + ((org.polarsys.capella.core.data.pa.PhysicalComponent) type).getName());
                    return (org.polarsys.capella.core.data.pa.PhysicalComponent) type;
                }
            }
        }
        return null;
    }

    /**
     * Creates or moves a Behaviour PC element on the diagram.
     * Handles three cases: replace mis-mapped existing, create new, or create at root.
     */
    private DDiagramElement deployBehaviorPC(DDiagram diagram,
            DDiagramElement existingDE,
            DNodeContainer parentContainer,
            org.polarsys.capella.core.data.cs.Part part,
            org.polarsys.capella.core.data.pa.PhysicalComponent behaviorPC) {

        if (existingDE instanceof DNodeContainer && parentContainer != null) {
            // Remove from current location and re-create with correct PAB_Deployment mapping
            removeFromParent(existingDE);
            org.eclipse.sirius.diagram.description.ContainerMapping deployMapping =
                DiagramServices.findContainerMapping(diagram, "PAB_Deployment", true);
            if (deployMapping != null) {
                DNodeContainer deployContainer =
                    org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE.createDNodeContainer();
                deployContainer.setTarget(part);
                deployContainer.setActualMapping(deployMapping);
                deployContainer.setVisible(true);
                DiagramServices.initializeStyle(deployContainer, deployMapping);
                parentContainer.getOwnedDiagramElements().add(deployContainer);
                System.out.println("[JAVA] PAB: \u2705 REPLACED with PAB_Deployment mapping: '"
                        + behaviorPC.getName() + "' inside '"
                        + behaviorPC.eContainer() + "'");
                return deployContainer;
            } else {
                // Fallback: move existing element
                parentContainer.getOwnedDiagramElements().add((DNodeContainer) existingDE);
                System.out.println("[JAVA] PAB: \u26A0\uFE0F PAB_Deployment mapping not found, moved with PAB_PC mapping");
                return existingDE;
            }
        }

        if (parentContainer != null) {
            // No existing element — create fresh with PAB_Deployment mapping
            org.eclipse.sirius.diagram.description.ContainerMapping deployMapping =
                DiagramServices.findContainerMapping(diagram, "PAB_Deployment", true);
            if (deployMapping != null) {
                DNodeContainer newContainer =
                    org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE.createDNodeContainer();
                newContainer.setTarget(part);
                newContainer.setActualMapping(deployMapping);
                newContainer.setVisible(true);
                DiagramServices.initializeStyle(newContainer, deployMapping);
                parentContainer.getOwnedDiagramElements().add(newContainer);
                System.out.println("[JAVA] PAB: \u2705 CREATED with PAB_Deployment: '"
                        + behaviorPC.getName() + "'");
                return newContainer;
            }
        }

        if (existingDE != null) return existingDE;  // exists, no parent — leave in place

        // Last resort: create at root level
        return DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
    }

    /**
     * Places a single Physical Function inside the correct Behaviour PC container.
     */
    private DDiagramElement placeSingleFunction(DDiagram diagram,
            org.polarsys.capella.core.data.pa.PhysicalFunction pf,
            org.polarsys.capella.core.data.pa.PhysicalComponent pc,
            DNodeContainer pcContainer,
            DDiagramElement existingFuncDE) {

        if (existingFuncDE != null && pcContainer != null) {
            EObject funcParent = existingFuncDE.eContainer();
            if (funcParent != pcContainer) {
                removeFromParent(existingFuncDE);
                pcContainer.getOwnedDiagramElements().add(existingFuncDE);
                System.out.println("[JAVA] PAB: \u2705 MOVED function '"
                        + pf.getName() + "' INTO '" + pc.getName() + "'");
            }
            return existingFuncDE;
        }
        if (pcContainer != null) {
            return DiagramServices.createNodeNestedInContainer(
                    session, diagramName, pcContainer, pf, "PAB Physical Function");
        }
        // Fallback to semantic parent
        EObject containerSemantic = pc.getRepresentingParts().isEmpty()
                ? pc : pc.getRepresentingParts().get(0);
        return DiagramServices.createNodeNested(
                session, diagramName, containerSemantic, pf, "PAB Physical Function");
    }

    // ── Small utilities ───────────────────────────────────────────────────────

    /** Looks up the DNodeContainer for {@code key} (falls back to Part key). */
    private DNodeContainer resolveParentContainer(
            org.polarsys.capella.core.data.pa.PhysicalComponent pc,
            Map<EObject, DNodeContainer> containerMap) {
        if (pc == null) return null;
        DNodeContainer c = containerMap.get(pc);
        if (c == null && !pc.getRepresentingParts().isEmpty()) {
            c = containerMap.get(pc.getRepresentingParts().get(0));
        }
        return c;
    }

    /** Searches the diagram recursively for a pre-existing element for {@code semantic}. */
    private DDiagramElement findExistingElement(DDiagram diagram, EObject primary, EObject fallback) {
        DDiagramElement de =
            DiagramServices.findDiagramElementRecursive(diagram.getOwnedDiagramElements(), primary);
        if (de == null) {
            de = DiagramServices.findDiagramElementRecursive(diagram.getOwnedDiagramElements(), fallback);
        }
        return de;
    }

    /** Removes {@code de} from its current Sirius parent container or diagram. */
    private void removeFromParent(DDiagramElement de) {
        EObject currentParent = de.eContainer();
        if (currentParent instanceof DDiagram) {
            ((DDiagram) currentParent).getOwnedDiagramElements().remove(de);
        } else if (currentParent instanceof DNodeContainer) {
            ((DNodeContainer) currentParent).getOwnedDiagramElements().remove(de);
        }
    }

    /** Ensures every created element is visible. */
    private void forceVisibility(List<DDiagramElement> elements) {
        for (DDiagramElement de : elements) {
            if (de != null) de.setVisible(true);
        }
    }

    private void logDiagramStats(DDiagram diagram,
            List<org.polarsys.capella.core.data.pa.PhysicalComponent> nodePCs,
            List<org.polarsys.capella.core.data.pa.PhysicalComponent> behaviorPCs) {
        System.out.println("[JAVA] PAB: Found " + nodePCs.size()
                + " Node PCs and " + behaviorPCs.size() + " Behavior PCs");
        System.out.println("[JAVA] PAB: Sirius sync placed "
                + diagram.getOwnedDiagramElements().size() + " elements at diagram root");
        for (DDiagramElement rootDE : diagram.getOwnedDiagramElements()) {
            String targetName = getElementName(rootDE.getTarget());
            System.out.println("[JAVA] PAB:   root element: "
                    + rootDE.getClass().getSimpleName() + " -> " + targetName
                    + " (mapping: " + (rootDE.getMapping() != null
                            ? rootDE.getMapping().getName() : "null") + ")");
        }
    }

    private String getElementName(EObject target) {
        if (target == null) return "?";
        try {
            org.eclipse.emf.ecore.EStructuralFeature nf = target.eClass().getEStructuralFeature("name");
            if (nf != null) return String.valueOf(target.eGet(nf));
        } catch (Exception ignored) { }
        return "?";
    }

    /** Opens the diagram editor. */
    private void openEditor() {
        if (result[0] != null && result[0].startsWith("SUCCESS")) {
            DDiagram pabDiagram = DiagramServices.getAbstractDDiagram(session, diagramName);
            if (pabDiagram != null) {
                org.eclipse.sirius.ui.business.api.dialect.DialectUIManager.INSTANCE
                    .openEditor(session, pabDiagram, new NullProgressMonitor());
            }
        }
    }
}
