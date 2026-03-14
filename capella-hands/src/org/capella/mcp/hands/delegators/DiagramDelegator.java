package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.*;

import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.ui.PlatformUI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.common.util.TreeIterator;
import org.polarsys.capella.core.data.la.LogicalFunction;

public class DiagramDelegator {

    public String refreshOpenDiagrams() {
        org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
        if (session != null) {
            DiagramHelper.refreshAll(session);
            return "SUCCESS: Refresh triggered.";
        }
        return "ERROR: No active session.";
    }

    public String createLogicalArchitectureBlank(String diagramName) {
        return createLabDiagram(diagramName, "");
    }

    public String createLabDiagram(final String diagramName, final String targetComponentNames) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                            .findLogicalArchitecture(project);

                    if (la == null) {
                        result[0] = "ERROR: Logical Architecture layer not found.";
                        return;
                    }

                    org.eclipse.emf.ecore.EObject laRoot = la;
                    org.eclipse.emf.ecore.EObject engineeringRoot = la.eContainer();

                    org.eclipse.emf.ecore.EObject foundRoot = laRoot;
                    System.out.println("[JAVA] \ud83d\udd0d Attempting to find LAB description...");
                    org.eclipse.sirius.viewpoint.description.RepresentationDescription desc = DiagramHelper
                            .findDescription(session, laRoot, "Logical Architecture Blank");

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
                        System.out.println(
                                "[JAVA] \ud83d\udd04 Activating Logical Architecture viewpoint and RETRYING...");
                        foundRoot = laRoot;
                        SessionHelper.activateViewpoint(session, "Logical Architecture");
                        desc = DiagramHelper.findDescription(session, laRoot, "Logical Architecture Blank");
                    }

                    if (desc == null) {
                        result[0] = "ERROR: Could not find 'Logical Architecture Blank' description.";
                        return;
                    }

                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = desc;
                    final org.eclipse.emf.ecore.EObject finalRoot = foundRoot;
                    org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance()
                            .getExecutionManager(session.getTransactionalEditingDomain());

                    // COMMAND 1: Create diagram (Sirius sync runs here)
                    em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            DiagramHelper.createDiagram(session, finalRoot, finalDesc, diagramName);
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
                    });

                    // Pump event queue
                    long t0LAB = System.currentTimeMillis();
                    while (System.currentTimeMillis() - t0LAB < 1200) {
                        if (!PlatformUI.getWorkbench().getDisplay().readAndDispatch()) {
                            try {
                                Thread.sleep(30);
                            } catch (Exception ignored) {
                            }
                        }
                    }

                    // COMMAND 2: Add elements nested (after sync settles)
                    em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            try {
                                // CRITICAL: Turn off Sirius synchronization
                                org.eclipse.sirius.diagram.DDiagram diagramObj = DiagramServices
                                        .getAbstractDDiagram(session, diagramName);
                                if (diagramObj != null) {
                                    // DiagramServices.unsynchronize(diagramObj);
                                }

                                // Find root Logical Component (the canvas root - Logical System)
                                org.polarsys.capella.core.data.la.LogicalComponent mainLC = null;
                                org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> itLA = la
                                        .eAllContents();
                                while (itLA.hasNext()) {
                                    org.eclipse.emf.ecore.EObject objLA = itLA.next();
                                    if (objLA instanceof org.polarsys.capella.core.data.la.LogicalComponent) {
                                        org.polarsys.capella.core.data.la.LogicalComponent lc = (org.polarsys.capella.core.data.la.LogicalComponent) objLA;
                                        if (!lc.isActor() && !(lc
                                                .eContainer() instanceof org.polarsys.capella.core.data.la.LogicalComponent)) {
                                            mainLC = lc;
                                            break;
                                        }
                                    }
                                }

                                if (mainLC == null) {
                                    result[0] = "ERROR: Root Logical Component (Logical System) not found.";
                                    return;
                                }

                                // STEP 1: Place root Logical System on canvas first
                                org.eclipse.emf.ecore.EObject rootSemantic = mainLC;
                                if (!mainLC.getRepresentingParts().isEmpty()) {
                                    rootSemantic = mainLC.getRepresentingParts().get(0);
                                }

                                java.util.List<org.eclipse.sirius.diagram.DDiagramElement> createdElements = new java.util.ArrayList<>();
                                org.eclipse.sirius.diagram.DDiagramElement rootDE = DiagramServices.createContainer(
                                        session, diagramName, rootSemantic, "Logical System");
                                if (rootDE == null) {
                                    rootDE = DiagramServices.createContainer(session, diagramName, rootSemantic,
                                            "LAB Logical System");
                                }
                                if (rootDE == null) {
                                    rootDE = DiagramServices.createContainer(session, diagramName, rootSemantic,
                                            "Logical Component");
                                }
                                if (rootDE == null) {
                                    rootDE = DiagramServices.createContainer(session, diagramName, rootSemantic,
                                            "LAB Logical Component");
                                }
                                if (rootDE != null) {
                                    createdElements.add(rootDE);
                                }

                                // STEP 1b: Visualize LOGICAL ACTORS on the diagram
                                org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> itActors = la
                                        .eAllContents();
                                while (itActors.hasNext()) {
                                    org.eclipse.emf.ecore.EObject actorObj = itActors.next();
                                    if (actorObj instanceof org.polarsys.capella.core.data.la.LogicalComponent) {
                                        org.polarsys.capella.core.data.la.LogicalComponent lc = (org.polarsys.capella.core.data.la.LogicalComponent) actorObj;
                                        if (lc.isActor()) {
                                            System.out.println(
                                                    "[JAVA] 📦 Visualizing Logical Actor: " + lc.getName());
                                            EObject actorSemantic = lc;
                                            if (!lc.getRepresentingParts().isEmpty()) {
                                                actorSemantic = lc.getRepresentingParts().get(0);
                                            }
                                            org.eclipse.sirius.diagram.DDiagramElement actorDE = DiagramServices
                                                    .createContainer(session, diagramName, actorSemantic,
                                                            "LAB Logical Actor");
                                            if (actorDE == null)
                                                actorDE = DiagramServices.createContainer(session, diagramName,
                                                        actorSemantic, "Logical Actor");
                                            if (actorDE == null)
                                                actorDE = DiagramServices.createContainer(session, diagramName,
                                                        actorSemantic, "LAB Logical Component");

                                            if (actorDE != null) {
                                                createdElements.add(actorDE);
                                                // Nest actor's allocated functions inside
                                                EObject actorParentSemantic = actorSemantic;
                                                for (org.polarsys.capella.core.data.fa.AbstractFunction func : lc
                                                        .getAllocatedFunctions()) {
                                                    org.eclipse.sirius.diagram.DDiagramElement funcDE = DiagramServices
                                                            .createNodeNested(session, diagramName,
                                                                    actorParentSemantic, func,
                                                                    "LAB Logical Function");
                                                    if (funcDE == null)
                                                        funcDE = DiagramServices.createNodeNested(session,
                                                                diagramName, actorParentSemantic, func,
                                                                "Logical Function");
                                                    if (funcDE != null)
                                                        createdElements.add(funcDE);
                                                }
                                            }
                                        }
                                    }
                                }

                                // STEP 2: Process multiple components
                                if (targetComponentNames != null && !targetComponentNames.trim().isEmpty()) {
                                    String[] names = targetComponentNames.split(",");
                                    for (String rawName : names) {
                                        String compName = rawName.trim();
                                        if (compName.isEmpty())
                                            continue;

                                        org.polarsys.capella.core.data.la.LogicalComponent targetComp = ModelHelper
                                                .findLogicalComponentByName(la, compName);
                                        if (targetComp != null) {
                                            org.polarsys.capella.core.data.cs.Part partToInsert = null;
                                            if (!targetComp.getRepresentingParts().isEmpty()) {
                                                partToInsert = targetComp.getRepresentingParts().get(0);
                                            }

                                            org.eclipse.sirius.diagram.DDiagramElement targetDE = null;

                                            if (partToInsert != null) {
                                                targetDE = DiagramServices.createContainerNested(session,
                                                        diagramName, rootSemantic,
                                                        partToInsert, "LAB Logical Component");
                                                if (targetDE == null) {
                                                    targetDE = DiagramServices.createContainerNested(session,
                                                            diagramName, rootSemantic,
                                                            partToInsert, "Logical Component");
                                                }
                                            } else {
                                                targetDE = DiagramServices.createContainerNested(session,
                                                        diagramName, rootSemantic,
                                                        targetComp, "LAB Logical Component");
                                                if (targetDE == null) {
                                                    targetDE = DiagramServices.createContainerNested(session,
                                                            diagramName, rootSemantic,
                                                            targetComp, "Logical Component");
                                                }
                                            }

                                            if (targetDE != null) {
                                                createdElements.add(targetDE);

                                                // STEP 3: Insert ALL functions into the LAB diagram.
                                                // If allocated, nest inside this component.
                                                // If unallocated, we will handle it later or place on canvas.
                                                org.eclipse.emf.ecore.EObject functionParentSemantic = (partToInsert != null)
                                                        ? partToInsert
                                                        : targetComp;
                                                for (org.polarsys.capella.core.data.fa.AbstractFunction func : targetComp
                                                        .getAllocatedFunctions()) {
                                                    org.eclipse.sirius.diagram.DDiagramElement de = DiagramServices
                                                            .createNodeNested(session, diagramName,
                                                                    functionParentSemantic, func,
                                                                    "LAB Logical Function");
                                                    if (de == null) {
                                                        de = DiagramServices.createNodeNested(session, diagramName,
                                                                functionParentSemantic, func, "Logical Function");
                                                    }
                                                    if (de != null) {
                                                        createdElements.add(de);
                                                    }
                                                }

                                                // Temporary fallback: place top-level functions on canvas if
                                                // unallocated
                                                final org.polarsys.capella.core.data.la.LogicalComponent rootLC = mainLC;
                                                TreeIterator<EObject> itLABFallback = la.eAllContents();
                                                while (itLABFallback.hasNext()) {
                                                    EObject objLA = itLABFallback.next();
                                                    if (objLA instanceof LogicalFunction) {
                                                        LogicalFunction lf = (LogicalFunction) objLA;
                                                        if (lf.getName() != null && !lf.getName().contains("Root")) {
                                                            boolean isAllocated = false;
                                                            // Simplified allocation check: check project wide
                                                            for (org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation a : lf
                                                                    .getComponentFunctionalAllocations()) {
                                                                if (a.getSourceElement() != null) {
                                                                    isAllocated = true;
                                                                    break;
                                                                }
                                                            }

                                                            if (!isAllocated) {
                                                                org.eclipse.sirius.diagram.DDiagramElement de = DiagramServices
                                                                        .createNodeNested(session, diagramName,
                                                                                rootSemantic, lf,
                                                                                "LAB Logical Function");
                                                                if (de == null)
                                                                    de = DiagramServices.createNodeNested(session,
                                                                            diagramName, rootSemantic, lf,
                                                                            "Logical Function");
                                                                if (de != null)
                                                                    createdElements.add(de);
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // FORCE VISIBILITY
                                for (org.eclipse.sirius.diagram.DDiagramElement de : createdElements) {
                                    if (de != null)
                                        de.setVisible(true);
                                }

                                DiagramServices.forceRefreshDiagram(session, diagramName);
                                DiagramServices.visualizeExistingExchanges(session, diagramName);
                                DiagramServices.forceRefreshDiagram(session, diagramName);
                                session.save(new NullProgressMonitor());
                                result[0] = "SUCCESS: Created LAB diagram '" + diagramName + "'.";
                            } catch (Exception e) {
                                e.printStackTrace();
                                result[0] = "ERROR: " + e.getMessage();
                            }
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
                    });

                    // Refresh inside a write transaction to prevent IllegalStateException
                    // when Sirius tries to update DEdge labels during synchronization.
                    org.eclipse.sirius.diagram.DDiagram labDiagram = DiagramServices.getAbstractDDiagram(session,
                            diagramName);
                    if (labDiagram != null && result[0] != null && result[0].startsWith("SUCCESS")) {
                        final org.eclipse.sirius.diagram.DDiagram finalDiagram = labDiagram;
                        org.eclipse.emf.transaction.TransactionalEditingDomain domain2 = session
                                .getTransactionalEditingDomain();
                        domain2.getCommandStack().execute(
                                new org.eclipse.emf.transaction.RecordingCommand(domain2, "Refresh Diagram") {
                                    @Override
                                    protected void doExecute() {
                                        org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(
                                                finalDiagram, new NullProgressMonitor());
                                    }
                                });
                        org.eclipse.sirius.ui.business.api.dialect.DialectUIManager.INSTANCE.openEditor(session,
                                labDiagram, new NullProgressMonitor());
                    }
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

    public String createSabDiagram(final String diagramName, final String targetComponentName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);

                    if (sa == null) {
                        result[0] = "ERROR: System Analysis layer not found.";
                        return;
                    }

                    org.eclipse.emf.ecore.EObject saRoot = sa;
                    org.eclipse.emf.ecore.EObject engineeringRoot = sa.eContainer();

                    org.eclipse.emf.ecore.EObject foundRoot = saRoot;
                    System.out.println("[JAVA] \ud83d\udd0d Attempting to find SAB description...");
                    org.eclipse.sirius.viewpoint.description.RepresentationDescription desc = DiagramHelper
                            .findDescription(session, saRoot, "System Architecture Blank");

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
                        System.out.println("[JAVA] \ud83d\udd04 Activating System Analysis viewpoint and RETRYING...");
                        foundRoot = saRoot;
                        SessionHelper.activateViewpoint(session, "System Analysis");
                        desc = DiagramHelper.findDescription(session, saRoot, "System Architecture Blank");
                    }

                    if (desc == null) {
                        result[0] = "ERROR: Could not find 'System Architecture Blank' description.";
                        return;
                    }

                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = desc;
                    final org.eclipse.emf.ecore.EObject finalRoot = foundRoot;
                    org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance()
                            .getExecutionManager(session.getTransactionalEditingDomain());

                    // COMMAND 1: Create blank diagram (Sirius synchronized refresh runs here)
                    em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            DiagramHelper.createDiagram(session, finalRoot, finalDesc, diagramName);
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
                    });

                    // Pump event queue ~1.2s so Sirius async callbacks from cmd1 complete
                    long t0SAB = System.currentTimeMillis();
                    while (System.currentTimeMillis() - t0SAB < 1200) {
                        if (!PlatformUI.getWorkbench().getDisplay().readAndDispatch()) {
                            try {
                                Thread.sleep(30);
                            } catch (Exception ignored) {
                            }
                        }
                    }

                    // COMMAND 2: Add NavigationSystem and its functions (fresh transaction, after
                    // sync settles)
                    em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            try {
                                org.polarsys.capella.core.data.ctx.SystemComponent mainSystem = (org.polarsys.capella.core.data.ctx.SystemComponent) sa
                                        .getSystem();
                                org.eclipse.emf.ecore.EObject parentSemantic = mainSystem;
                                if (!mainSystem.getRepresentingParts().isEmpty()) {
                                    parentSemantic = mainSystem.getRepresentingParts().get(0);
                                }

                                // Keep diagram synchronized for now to ensure GMF notation is created
                                // org.eclipse.sirius.diagram.DDiagram diagramObj = DiagramServices
                                // .getAbstractDDiagram(session, diagramName);
                                // if (diagramObj != null) {
                                // DiagramServices.unsynchronize(diagramObj);
                                // }

                                // 2. Ensure ROOT SYSTEM is on canvas first (after unsync so it persists)
                                org.eclipse.sirius.diagram.DDiagramElement rootDE = DiagramServices
                                        .createContainer(session, diagramName, parentSemantic, "System System");

                                java.util.List<org.eclipse.sirius.diagram.DDiagramElement> createdElements = new java.util.ArrayList<>();
                                if (rootDE != null)
                                    createdElements.add(rootDE);

                                // Map to track specialized containers for nesting
                                java.util.Map<org.eclipse.emf.ecore.EObject, org.eclipse.sirius.diagram.DDiagramElement> specializedContainers = new java.util.HashMap<>();
                                if (rootDE != null) {
                                    specializedContainers.put(parentSemantic, rootDE);
                                    specializedContainers.put(mainSystem, rootDE);
                                }

                                // STEP 2: Visualize ACTORS using the 'System Actors' container
                                org.polarsys.capella.core.data.ctx.SystemComponentPkg actorPkg = ModelHelper
                                        .getOrCreateSystemActorPkg(sa);
                                for (EObject actorObj : actorPkg.eContents()) {
                                    if (actorObj instanceof org.polarsys.capella.core.data.ctx.SystemComponent) {
                                        org.polarsys.capella.core.data.ctx.SystemComponent sc = (org.polarsys.capella.core.data.ctx.SystemComponent) actorObj;
                                        if (sc.isActor()) {
                                            System.out
                                                    .println("[JAVA] 📦 Visualizing Actor: " + sc.getName());
                                            // Use the Part for the actor if available
                                            EObject actorSemantic = sc;
                                            if (!sc.getRepresentingParts().isEmpty()) {
                                                actorSemantic = sc.getRepresentingParts().get(0);
                                            }
                                            org.eclipse.sirius.diagram.DDiagramElement actorDE = DiagramServices
                                                    .createContainer(session, diagramName, actorSemantic,
                                                            "System Actors");
                                            if (actorDE == null)
                                                actorDE = DiagramServices.createContainer(session, diagramName,
                                                        actorSemantic, "CA Actor");
                                            if (actorDE == null)
                                                actorDE = DiagramServices.createContainer(session, diagramName,
                                                        actorSemantic, "Actor");

                                            if (actorDE != null) {
                                                createdElements.add(actorDE);
                                                specializedContainers.put(sc, actorDE);
                                                specializedContainers.put(actorSemantic, actorDE);
                                            }
                                        }
                                    }
                                }

                                // STEP 3: Visualize ALL functions (nesting them inside System or Actors)
                                TreeIterator<EObject> itSABFallback = sa.eAllContents();
                                while (itSABFallback.hasNext()) {
                                    EObject objSAB = itSABFallback.next();
                                    if (objSAB instanceof org.polarsys.capella.core.data.fa.AbstractFunction) {
                                        org.polarsys.capella.core.data.fa.AbstractFunction f = (org.polarsys.capella.core.data.fa.AbstractFunction) objSAB;
                                        if (f.getName() != null && !f.getName().contains("Root")) {

                                            org.eclipse.emf.ecore.EObject parentSemanticForFunction = parentSemantic; // default
                                                                                                                      // to
                                                                                                                      // main
                                                                                                                      // System
                                                                                                                      // box

                                            // Check if it's allocated to an Actor instead
                                            if (!f.getComponentFunctionalAllocations().isEmpty()
                                                    || !f.getAllocationBlocks().isEmpty()) {
                                                for (org.polarsys.capella.core.data.fa.AbstractFunctionalBlock block : f
                                                        .getAllocationBlocks()) {
                                                    if (block instanceof org.polarsys.capella.core.data.ctx.SystemComponent
                                                            && ((org.polarsys.capella.core.data.ctx.SystemComponent) block)
                                                                    .isActor()) {
                                                        parentSemanticForFunction = block;
                                                        if (!((org.polarsys.capella.core.data.ctx.SystemComponent) block)
                                                                .getRepresentingParts().isEmpty()) {
                                                            parentSemanticForFunction = ((org.polarsys.capella.core.data.ctx.SystemComponent) block)
                                                                    .getRepresentingParts().get(0);
                                                        }
                                                        break;
                                                    }
                                                }
                                            }

                                            // Try to find the container in our map for faster/reliable nesting
                                            org.eclipse.sirius.diagram.DDiagramElement parentDE = specializedContainers
                                                    .get(parentSemanticForFunction);

                                            org.eclipse.sirius.diagram.DDiagramElement de;
                                            if (parentDE instanceof org.eclipse.sirius.diagram.DNodeContainer) {
                                                // Create node nested directly in the found container
                                                de = DiagramServices.createNodeNestedInContainer(session, diagramName,
                                                        (org.eclipse.sirius.diagram.DNodeContainer) parentDE, f,
                                                        "CA System Function");
                                            } else {
                                                // Fallback to searching
                                                de = DiagramServices.createNodeNested(session, diagramName,
                                                        parentSemanticForFunction, f, "CA System Function");
                                            }

                                            if (de != null) {
                                                createdElements.add(de);
                                            }
                                        }
                                    }
                                }

                                // REFRESH FIRST to sync ports
                                System.out.println("[JAVA] 🔄 Refreshing to sync ports...");
                                DiagramServices.forceRefreshDiagram(session, diagramName);

                                // STEP 4: Visualize functional exchanges
                                System.out.println("[JAVA] 🔗 Visualizing existing exchanges...");
                                DiagramServices.visualizeExistingExchanges(session, diagramName);

                                System.out.println("[JAVA] 🔄 Final routing refresh...");
                                DiagramServices.forceRefreshDiagram(session, diagramName);

                                session.save(new NullProgressMonitor());
                                result[0] = "SUCCESS: Created SAB diagram '" + diagramName
                                        + "' with component '" + targetComponentName + "'. Check elements: "
                                        + createdElements.size();
                            } catch (Exception e) {
                                System.err.println("[JAVA] ❌ ERROR in diagram creation: " + e.getMessage());
                                e.printStackTrace();
                                result[0] = "ERROR: " + e.getMessage();
                            }
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
                    });

                    // Open editor after both commits so GMF canonical policy creates fresh notation
                    if (result[0] != null && result[0].startsWith("SUCCESS")) {
                        org.eclipse.sirius.diagram.DDiagram sabDiagram = DiagramServices.getAbstractDDiagram(session,
                                diagramName);
                        if (sabDiagram != null) {
                            org.eclipse.sirius.ui.business.api.dialect.DialectUIManager.INSTANCE
                                    .openEditor(session, sabDiagram, new NullProgressMonitor());
                        }
                    }
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String createDiagram(String diagramName, String viewpointName, String representationName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    EObject targetRoot = null;

                    if ("Logical Architecture".equals(viewpointName)) {
                        targetRoot = ModelHelper.getOrCreateLogicalPkg(ModelHelper.findLogicalArchitecture(project));
                    } else {
                        targetRoot = ModelHelper.getOrCreatePhysicalPkg(ModelHelper.findPhysicalArchitecture(project));
                    }

                    org.eclipse.sirius.viewpoint.description.RepresentationDescription desc = DiagramHelper
                            .findDescription(session, targetRoot,
                                    representationName);
                    if (desc == null) {
                        SessionHelper.activateViewpoint(session, viewpointName);
                        desc = DiagramHelper.findDescription(session, targetRoot, representationName);
                    }

                    if (desc == null) {
                        result[0] = "ERROR: Could not find " + representationName + " description.";
                        return;
                    }

                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = desc;
                    final EObject finalRoot = targetRoot;
                    org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance()
                            .getExecutionManager(session.getTransactionalEditingDomain());

                    em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            DiagramHelper.createDiagram(session, finalRoot, finalDesc, diagramName);
                            try {
                                session.save(new NullProgressMonitor());
                            } catch (Exception e) {
                            }
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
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

    public String refreshDiagram(final String diagramName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.sirius.diagram.DDiagram diagram = DiagramServices.getAbstractDDiagram(session,
                            diagramName);
                    if (diagram == null) {
                        result[0] = "ERROR: Diagram '" + diagramName + "' not found.";
                        return;
                    }
                    org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance()
                            .getExecutionManager(session.getTransactionalEditingDomain());
                    em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(diagram,
                                    new NullProgressMonitor());
                            DiagramServices.visualizeExistingExchanges(session, diagramName);
                            try {
                                session.save(new NullProgressMonitor());
                            } catch (Exception e) {
                            }
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
                    });
                    result[0] = "SUCCESS: Refreshed diagram '" + diagramName
                            + "'. Allocated functions should now be visible.";
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }
}
