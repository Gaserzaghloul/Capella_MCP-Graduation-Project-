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
            // Auto-heal PAB diagrams before refresh so they nest behaviors into nodes
            // even if the user created the PAB too early / without target_node_names.
            try {
                for (org.eclipse.sirius.viewpoint.DRepresentation rep : org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                        .getAllRepresentations(session)) {
                    if (rep != null && rep.getName() != null && rep.getName().contains("PAB")) {
                        createPabDiagram(rep.getName(), "");
                    }
                }
            } catch (Exception ignored) {
            }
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
                                java.util.List<String> namesToProcess = new java.util.ArrayList<>();
                                if (targetComponentNames != null && !targetComponentNames.trim().isEmpty()) {
                                    String[] names = targetComponentNames.split(",");
                                    for (String rawName : names) {
                                        if (!rawName.trim().isEmpty())
                                            namesToProcess.add(rawName.trim());
                                    }
                                } else {
                                    // AUTOMATIC: Find all logical components (excluding actors and the root system)
                                    org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> itLA2 = la
                                            .eAllContents();
                                    while (itLA2.hasNext()) {
                                        org.eclipse.emf.ecore.EObject objLA = itLA2.next();
                                        if (objLA instanceof org.polarsys.capella.core.data.la.LogicalComponent) {
                                            org.polarsys.capella.core.data.la.LogicalComponent lc = (org.polarsys.capella.core.data.la.LogicalComponent) objLA;
                                            if (!lc.isActor() && lc != mainLC && lc.getName() != null) {
                                                namesToProcess.add(lc.getName());
                                            }
                                        }
                                    }
                                }

                                for (String compName : namesToProcess) {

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
                                        }
                                    }
                                }

                                // Temporary fallback: place top-level functions on canvas if unallocated
                                final org.polarsys.capella.core.data.la.LogicalComponent rootLC = mainLC;
                                org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> itLABFallback = la
                                        .eAllContents();
                                while (itLABFallback.hasNext()) {
                                    org.eclipse.emf.ecore.EObject objLA = itLABFallback.next();
                                    if (objLA instanceof org.polarsys.capella.core.data.la.LogicalFunction) {
                                        org.polarsys.capella.core.data.la.LogicalFunction lf = (org.polarsys.capella.core.data.la.LogicalFunction) objLA;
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

                                // FORCE VISIBILITY
                                for (org.eclipse.sirius.diagram.DDiagramElement de : createdElements) {
                                    if (de != null)
                                        de.setVisible(true);
                                }

                                DiagramServices.forceRefreshDiagram(session, diagramName);
                                DiagramServices.visualizeExistingExchanges(session, diagramName);
                                DiagramServices.forceRefreshDiagram(session, diagramName);
                                if (!ExecutionHelper.isDeferSave())
                                    session.save(new NullProgressMonitor());
                                ;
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
                                        long t0 = System.nanoTime();
                                        org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(
                                                finalDiagram, new NullProgressMonitor());
                                        MetricsAccumulator.addRefreshNanos(System.nanoTime() - t0);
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

                                if (!ExecutionHelper.isDeferSave())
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
                                if (!ExecutionHelper.isDeferSave())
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
                            long t0 = System.nanoTime();
                            org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(diagram,
                                    new NullProgressMonitor());
                            MetricsAccumulator.addRefreshNanos(System.nanoTime() - t0);
                            DiagramServices.visualizeExistingExchanges(session, diagramName);
                            try {
                                if (!ExecutionHelper.isDeferSave())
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

    public String createPabDiagram(final String diagramName, final String targetNodeNames) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                            .findPhysicalArchitecture(project);

                    if (pa == null) {
                        result[0] = "ERROR: Physical Architecture layer not found.";
                        return;
                    }

                    org.eclipse.emf.ecore.EObject paRoot = pa;
                    org.eclipse.emf.ecore.EObject engineeringRoot = pa.eContainer();

                    org.eclipse.emf.ecore.EObject foundRoot = paRoot;
                    System.out.println("[JAVA] \ud83d\udd0d Attempting to find PAB description...");
                    org.eclipse.sirius.viewpoint.description.RepresentationDescription desc = DiagramHelper
                            .findDescription(session, paRoot, "Physical Architecture Blank");

                    if (desc == null && engineeringRoot != null) {
                        System.out.println("[JAVA]   - Trying SystemEngineering root instead...");
                        foundRoot = engineeringRoot;
                        desc = DiagramHelper.findDescription(session, engineeringRoot,
                                "Physical Architecture Blank");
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
                        System.out.println(
                                "[JAVA] \ud83d\udd04 Activating Physical Architecture viewpoint and RETRYING...");
                        foundRoot = paRoot;
                        SessionHelper.activateViewpoint(session, "Physical Architecture");
                        desc = DiagramHelper.findDescription(session, paRoot, "Physical Architecture Blank");
                        if (desc == null) {
                            foundRoot = engineeringRoot;
                            desc = DiagramHelper.findDescription(session, engineeringRoot,
                                    "Physical Architecture Blank");
                        }
                        if (desc == null) {
                            foundRoot = project;
                            desc = DiagramHelper.findDescription(session, project,
                                    "Physical Architecture Blank");
                        }
                    }

                    if (desc == null) {
                        result[0] = "ERROR: Could not find PAB description in any viewpoint.";
                        return;
                    }

                    System.out.println("[JAVA] \u2705 Found PAB description: " + desc.getName());
                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = desc;
                    final org.eclipse.emf.ecore.EObject finalRoot = foundRoot;

                    // If a diagram with the same name already exists, do NOT create a duplicate.
                    // We'll repopulate it in-place (idempotent behavior).
                    org.eclipse.sirius.diagram.DDiagram existingPab = DiagramServices.getAbstractDDiagram(session,
                            diagramName);
                    final boolean diagramAlreadyExists = (existingPab != null);

                    // Create blank PAB diagram (only if missing)
                    org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance()
                            .getExecutionManager(session.getTransactionalEditingDomain());

                    if (!diagramAlreadyExists) {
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

                        // Pump event queue to let Sirius synchronize (match SAB/LAB timing)
                        long t0PAB = System.currentTimeMillis();
                        while (System.currentTimeMillis() - t0PAB < 1200) {
                            if (!PlatformUI.getWorkbench().getDisplay().readAndDispatch()) {
                                try {
                                    Thread.sleep(30);
                                } catch (Exception ignored) {
                                }
                            }
                        }
                    }

                    // Populate the PAB diagram with elements
                    em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            try {
                                org.eclipse.sirius.diagram.DDiagram diagram = DiagramServices
                                        .getAbstractDDiagram(session, diagramName);
                                if (diagram == null) {
                                    result[0] = "ERROR: PAB diagram not found after creation.";
                                    return;
                                }

                                java.util.List<org.eclipse.sirius.diagram.DDiagramElement> createdElements = new java.util.ArrayList<>();

                                // Container map: semantic object -> DNodeContainer placed on diagram
                                java.util.Map<org.eclipse.emf.ecore.EObject, org.eclipse.sirius.diagram.DNodeContainer> containerMap = new java.util.HashMap<>();

                                // Collect all Physical Components
                                java.util.List<org.polarsys.capella.core.data.pa.PhysicalComponent> allNodePCs = new java.util.ArrayList<>();
                                java.util.List<org.polarsys.capella.core.data.pa.PhysicalComponent> allBehaviorPCs = new java.util.ArrayList<>();

                                org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
                                while (it.hasNext()) {
                                    EObject obj = it.next();
                                    if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                                        org.polarsys.capella.core.data.pa.PhysicalComponent pc = (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
                                        if (pc.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE) {
                                            allNodePCs.add(pc);
                                        } else if (pc
                                                .getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR) {
                                            allBehaviorPCs.add(pc);
                                        }
                                    }
                                }

                                System.out.println("[JAVA] PAB: Found " + allNodePCs.size() + " Node PCs and "
                                        + allBehaviorPCs.size() + " Behavior PCs");

                                // Log what Sirius sync already placed on the diagram
                                System.out.println(
                                        "[JAVA] PAB: Sirius sync placed " + diagram.getOwnedDiagramElements().size()
                                                + " elements at diagram root");
                                for (org.eclipse.sirius.diagram.DDiagramElement rootDE : diagram
                                        .getOwnedDiagramElements()) {
                                    String targetName = "?";
                                    if (rootDE.getTarget() != null) {
                                        try {
                                            org.eclipse.emf.ecore.EStructuralFeature nf = rootDE.getTarget().eClass()
                                                    .getEStructuralFeature("name");
                                            if (nf != null)
                                                targetName = String.valueOf(rootDE.getTarget().eGet(nf));
                                        } catch (Exception e) {
                                        }
                                    }
                                    System.out.println("[JAVA] PAB:   root element: "
                                            + rootDE.getClass().getSimpleName()
                                            + " -> " + targetName + " (mapping: "
                                            + (rootDE.getMapping() != null ? rootDE.getMapping().getName() : "null")
                                            + ")");
                                }

                                // 1. Find or create Node PC containers and register in containerMap
                                for (org.polarsys.capella.core.data.pa.PhysicalComponent nodePC : allNodePCs) {
                                    if (!nodePC.getRepresentingParts().isEmpty()) {
                                        org.polarsys.capella.core.data.cs.Part part = nodePC.getRepresentingParts()
                                                .get(0);

                                        // Check if Sirius sync already placed it
                                        org.eclipse.sirius.diagram.DDiagramElement existingDE = DiagramServices
                                                .findDiagramElementRecursive(
                                                        diagram.getOwnedDiagramElements(), part);
                                        if (existingDE == null) {
                                            existingDE = DiagramServices.findDiagramElementRecursive(
                                                    diagram.getOwnedDiagramElements(), nodePC);
                                        }

                                        if (existingDE instanceof org.eclipse.sirius.diagram.DNodeContainer) {
                                            // Already placed by Sirius sync - just track it
                                            org.eclipse.sirius.diagram.DNodeContainer nodeDNC = (org.eclipse.sirius.diagram.DNodeContainer) existingDE;
                                            containerMap.put(part, nodeDNC);
                                            containerMap.put(nodePC, nodeDNC);
                                            createdElements.add(nodeDNC);
                                            System.out.println("[JAVA] PAB: ✅ Found EXISTING Node PC '"
                                                    + nodePC.getName() + "' on diagram, tracked in containerMap");
                                        } else {
                                            // Not yet on diagram - create it
                                            org.eclipse.sirius.diagram.DNodeContainer de = DiagramServices
                                                    .createContainerNested(session, diagramName, null, part, "PAB_PC");
                                            if (de != null) {
                                                containerMap.put(part, de);
                                                containerMap.put(nodePC, de);
                                                createdElements.add(de);
                                                System.out.println("[JAVA] PAB: Created Node PC '"
                                                        + nodePC.getName() + "' and tracked in containerMap");
                                            }
                                        }
                                    }
                                }

                                // 2. For each Behaviour PC, MOVE it inside its parent Node PC container
                                for (org.polarsys.capella.core.data.pa.PhysicalComponent behaviorPC : allBehaviorPCs) {
                                    if (!behaviorPC.getRepresentingParts().isEmpty()) {
                                        org.polarsys.capella.core.data.cs.Part part = behaviorPC.getRepresentingParts()
                                                .get(0);

                                        // Find parent Node PC via multiple strategies
                                        org.polarsys.capella.core.data.pa.PhysicalComponent parentNodePC = null;

                                        // Strategy 1: Check physical ownership
                                        if (behaviorPC
                                                .eContainer() instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                                            org.polarsys.capella.core.data.pa.PhysicalComponent parentPC = (org.polarsys.capella.core.data.pa.PhysicalComponent) behaviorPC
                                                    .eContainer();
                                            if (parentPC
                                                    .getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE) {
                                                parentNodePC = parentPC;
                                                System.out.println("[JAVA] PAB: Found parent via ownership: "
                                                        + parentPC.getName());
                                            }
                                        }

                                        // Strategy 2: Check Part deployment links
                                        if (parentNodePC == null) {
                                            for (org.polarsys.capella.core.data.cs.AbstractDeploymentLink link : part
                                                    .getDeployingLinks()) {
                                                if (link != null && link.getLocation() != null) {
                                                    EObject location = link.getLocation();
                                                    if (location instanceof org.polarsys.capella.core.data.cs.Part) {
                                                        EObject type = ((org.polarsys.capella.core.data.cs.Part) location)
                                                                .getAbstractType();
                                                        if (type instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                                                            parentNodePC = (org.polarsys.capella.core.data.pa.PhysicalComponent) type;
                                                            System.out.println(
                                                                    "[JAVA] PAB: Found parent via Part deployingLinks: "
                                                                            + parentNodePC.getName());
                                                        }
                                                    }
                                                    break;
                                                }
                                            }
                                        }

                                        // Strategy 3: Check PA-level deployment links
                                        if (parentNodePC == null) {
                                            for (org.polarsys.capella.core.data.cs.AbstractDeploymentLink link : pa
                                                    .getOwnedDeployments()) {
                                                if (link instanceof org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink) {
                                                    org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink dl = (org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink) link;
                                                    if (dl.getDeployedElement() == part
                                                            || dl.getDeployedElement() == behaviorPC) {
                                                        EObject location = dl.getLocation();
                                                        if (location instanceof org.polarsys.capella.core.data.cs.Part) {
                                                            EObject type = ((org.polarsys.capella.core.data.cs.Part) location)
                                                                    .getAbstractType();
                                                            if (type instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                                                                parentNodePC = (org.polarsys.capella.core.data.pa.PhysicalComponent) type;
                                                                System.out.println(
                                                                        "[JAVA] PAB: Found parent via PA deployment: "
                                                                                + parentNodePC.getName());
                                                            }
                                                        }
                                                        break;
                                                    }
                                                }
                                            }
                                        }

                                        // Strategy 4: Scan ALL deployment links in the model tree
                                        if (parentNodePC == null) {
                                            org.eclipse.emf.common.util.TreeIterator<EObject> deployIt = pa
                                                    .eAllContents();
                                            while (deployIt.hasNext() && parentNodePC == null) {
                                                EObject dObj = deployIt.next();
                                                if (dObj instanceof org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink) {
                                                    org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink dl = (org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink) dObj;
                                                    if (dl.getDeployedElement() == part
                                                            || dl.getDeployedElement() == behaviorPC) {
                                                        EObject location = dl.getLocation();
                                                        if (location instanceof org.polarsys.capella.core.data.cs.Part) {
                                                            EObject type = ((org.polarsys.capella.core.data.cs.Part) location)
                                                                    .getAbstractType();
                                                            if (type instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                                                                parentNodePC = (org.polarsys.capella.core.data.pa.PhysicalComponent) type;
                                                                System.out.println(
                                                                        "[JAVA] PAB: Found parent via model tree scan: "
                                                                                + parentNodePC.getName());
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        System.out.println("[JAVA] PAB: Behavior PC '" + behaviorPC.getName()
                                                + "' -> parentNodePC: "
                                                + (parentNodePC != null ? parentNodePC.getName() : "NULL"));

                                        // Look up parent container from our map
                                        org.eclipse.sirius.diagram.DNodeContainer parentContainer = null;
                                        if (parentNodePC != null) {
                                            parentContainer = containerMap.get(parentNodePC);
                                            if (parentContainer == null
                                                    && !parentNodePC.getRepresentingParts().isEmpty()) {
                                                parentContainer = containerMap
                                                        .get(parentNodePC.getRepresentingParts().get(0));
                                            }
                                        }

                                        // Check if Sirius sync already created a diagram element for this Behavior PC
                                        org.eclipse.sirius.diagram.DDiagramElement existingDE = DiagramServices
                                                .findDiagramElementRecursive(
                                                        diagram.getOwnedDiagramElements(), part);
                                        if (existingDE == null) {
                                            existingDE = DiagramServices.findDiagramElementRecursive(
                                                    diagram.getOwnedDiagramElements(), behaviorPC);
                                        }

                                        org.eclipse.sirius.diagram.DDiagramElement de = null;

                                        if (existingDE instanceof org.eclipse.sirius.diagram.DNodeContainer
                                                && parentContainer != null) {
                                            // REMOVE existing element from Sirius sync (it has wrong PAB_PC mapping)
                                            // and CREATE a new one with correct PAB_Deployment mapping inside the Node
                                            // PC
                                            org.eclipse.sirius.diagram.DNodeContainer existingContainer = (org.eclipse.sirius.diagram.DNodeContainer) existingDE;
                                            EObject currentParent = existingDE.eContainer();

                                            // Remove the mis-mapped element from its current location
                                            if (currentParent instanceof org.eclipse.sirius.diagram.DDiagram) {
                                                ((org.eclipse.sirius.diagram.DDiagram) currentParent)
                                                        .getOwnedDiagramElements().remove(existingDE);
                                            } else if (currentParent instanceof org.eclipse.sirius.diagram.DNodeContainer) {
                                                ((org.eclipse.sirius.diagram.DNodeContainer) currentParent)
                                                        .getOwnedDiagramElements().remove(existingDE);
                                            }

                                            // Create new element with PAB_Deployment mapping (correct for deployed
                                            // BPCs)
                                            org.eclipse.sirius.diagram.description.ContainerMapping deployMapping = DiagramServices
                                                    .findContainerMapping(diagram, "PAB_Deployment", true);
                                            if (deployMapping != null) {
                                                org.eclipse.sirius.diagram.DNodeContainer deployContainer = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE
                                                        .createDNodeContainer();
                                                deployContainer.setTarget(part);
                                                deployContainer.setActualMapping(deployMapping);
                                                deployContainer.setVisible(true);
                                                DiagramServices.initializeStyle(deployContainer, deployMapping);
                                                parentContainer.getOwnedDiagramElements().add(deployContainer);
                                                de = deployContainer;
                                                System.out
                                                        .println("[JAVA] PAB: ✅ REPLACED with PAB_Deployment mapping: '"
                                                                + behaviorPC.getName() + "' inside Node PC '"
                                                                + parentNodePC.getName() + "'");
                                            } else {
                                                // Fallback: re-add existing element (better than losing it)
                                                parentContainer.getOwnedDiagramElements().add(existingContainer);
                                                de = existingContainer;
                                                System.out.println(
                                                        "[JAVA] PAB: ⚠️ PAB_Deployment mapping not found, moved with PAB_PC mapping");
                                            }
                                        } else if (parentContainer != null) {
                                            // No existing element - create fresh with PAB_Deployment mapping inside
                                            // parent
                                            org.eclipse.sirius.diagram.description.ContainerMapping deployMapping = DiagramServices
                                                    .findContainerMapping(diagram, "PAB_Deployment", true);
                                            if (deployMapping != null) {
                                                org.eclipse.sirius.diagram.DNodeContainer newContainer = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE
                                                        .createDNodeContainer();
                                                newContainer.setTarget(part);
                                                newContainer.setActualMapping(deployMapping);
                                                newContainer.setVisible(true);
                                                DiagramServices.initializeStyle(newContainer, deployMapping);
                                                parentContainer.getOwnedDiagramElements().add(newContainer);
                                                de = newContainer;
                                                System.out.println("[JAVA] PAB: ✅ CREATED with PAB_Deployment: '"
                                                        + behaviorPC.getName() + "' inside Node PC '"
                                                        + parentNodePC.getName() + "'");
                                            }
                                        } else if (existingDE != null) {
                                            // Exists but no parent to move to - leave in place
                                            de = existingDE;
                                        } else {
                                            // Nothing exists, no parent - create at root
                                            de = DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
                                        }

                                        if (de != null) {
                                            createdElements.add(de);
                                            if (de instanceof org.eclipse.sirius.diagram.DNodeContainer) {
                                                containerMap.put(part, (org.eclipse.sirius.diagram.DNodeContainer) de);
                                                containerMap.put(behaviorPC,
                                                        (org.eclipse.sirius.diagram.DNodeContainer) de);
                                            }
                                        }
                                    }
                                }

                                // 3. Place/move allocated Physical Functions inside Behaviour PCs
                                it = pa.eAllContents();
                                while (it.hasNext()) {
                                    EObject obj = it.next();
                                    if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                                        org.polarsys.capella.core.data.pa.PhysicalComponent pc = (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
                                        for (org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc : pc
                                                .getOwnedFunctionalAllocation()) {
                                            if (alloc
                                                    .getTargetElement() instanceof org.polarsys.capella.core.data.pa.PhysicalFunction) {
                                                org.polarsys.capella.core.data.pa.PhysicalFunction pf = (org.polarsys.capella.core.data.pa.PhysicalFunction) alloc
                                                        .getTargetElement();

                                                // Find parent PC container from map
                                                org.eclipse.sirius.diagram.DNodeContainer pcContainer = containerMap
                                                        .get(pc);
                                                if (pcContainer == null && !pc.getRepresentingParts().isEmpty()) {
                                                    pcContainer = containerMap.get(pc.getRepresentingParts().get(0));
                                                }

                                                // Check if function already exists on diagram
                                                org.eclipse.sirius.diagram.DDiagramElement existingFuncDE = DiagramServices
                                                        .findDiagramElementRecursive(
                                                                diagram.getOwnedDiagramElements(), pf);

                                                org.eclipse.sirius.diagram.DDiagramElement de = null;

                                                if (existingFuncDE != null && pcContainer != null) {
                                                    // MOVE function into the correct Behavior PC container
                                                    EObject funcParent = existingFuncDE.eContainer();
                                                    if (funcParent != pcContainer) {
                                                        if (funcParent instanceof org.eclipse.sirius.diagram.DDiagram) {
                                                            ((org.eclipse.sirius.diagram.DDiagram) funcParent)
                                                                    .getOwnedDiagramElements().remove(existingFuncDE);
                                                        } else if (funcParent instanceof org.eclipse.sirius.diagram.DNodeContainer) {
                                                            ((org.eclipse.sirius.diagram.DNodeContainer) funcParent)
                                                                    .getOwnedDiagramElements().remove(existingFuncDE);
                                                        }
                                                        pcContainer.getOwnedDiagramElements().add(existingFuncDE);
                                                        System.out.println("[JAVA] PAB: ✅ MOVED function '"
                                                                + pf.getName() + "' INTO '" + pc.getName() + "'");
                                                    }
                                                    de = existingFuncDE;
                                                } else if (pcContainer != null) {
                                                    // Create fresh inside parent
                                                    de = DiagramServices.createNodeNestedInContainer(session,
                                                            diagramName,
                                                            pcContainer, pf, "PAB Physical Function");
                                                } else {
                                                    // Fallback
                                                    org.eclipse.emf.ecore.EObject containerSemantic = pc;
                                                    if (!pc.getRepresentingParts().isEmpty()) {
                                                        containerSemantic = pc.getRepresentingParts().get(0);
                                                    }
                                                    de = DiagramServices.createNodeNested(session, diagramName,
                                                            containerSemantic, pf, "PAB Physical Function");
                                                }

                                                if (de != null) {
                                                    createdElements.add(de);
                                                    System.out.println("[JAVA] PAB: Function '"
                                                            + pf.getName() + "' placed in '" + pc.getName() + "'");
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
                                if (!ExecutionHelper.isDeferSave())
                                    session.save(new NullProgressMonitor());
                                result[0] = "SUCCESS: " + (diagramAlreadyExists ? "Updated" : "Created")
                                        + " PAB diagram '" + diagramName + "'.";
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

                    // Open editor directly (NO final DialectManager.refresh - it undoes manual
                    // nesting)
                    // Same pattern as successful SAB diagram creation
                    if (result[0] != null && result[0].startsWith("SUCCESS")) {
                        org.eclipse.sirius.diagram.DDiagram pabDiagram = DiagramServices.getAbstractDDiagram(session,
                                diagramName);
                        if (pabDiagram != null) {
                            org.eclipse.sirius.ui.business.api.dialect.DialectUIManager.INSTANCE.openEditor(session,
                                    pabDiagram, new NullProgressMonitor());
                        }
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
}
