package org.capella.mcp.hands;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.ui.PlatformUI;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.resources.IResource;
import org.eclipse.emf.common.util.TreeIterator;
import org.polarsys.capella.core.data.fa.AbstractFunction;
import org.polarsys.capella.core.data.la.LogicalComponent;
import org.polarsys.capella.core.data.la.LogicalFunction;
import org.polarsys.capella.core.data.ctx.SystemComponent;
import org.polarsys.capella.core.data.ctx.SystemFunction;

/**
 * Entry point exposed to Python via Py4J.
 * Delegates work to specialized helper classes.
 */
public class CapellaEntryPoint {

    /**
     * Executes a runnable on the UI thread if the workbench is running,
     * otherwise executes it directly (e.g., in headless CI environments).
     */
    private void runSafe(Runnable runnable) {
        try {
            if (PlatformUI.isWorkbenchRunning()) {
                PlatformUI.getWorkbench().getDisplay().syncExec(runnable);
            } else {
                runnable.run();
            }
        } catch (Exception e) {
            // Fallback for headless environments where PlatformUI might fail
            runnable.run();
        }
    }

    public String ping() {
        return "Pong from modular Capella Hands! \ud83c\udfaf";
    }

    public String mock_testing_python_testbench() {
        String message = "[TESTBENCH] SUCCESS: mock_testing_python_testbench executed successfully!";
        System.out.println(message);
        return message;
    }

    public String createLogicalComponent(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Logical Component") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                                            .findLogicalArchitecture(project);
                                    if (la != null) {
                                        // Find root Logical Component (Logical System)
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

                                        org.polarsys.capella.core.data.la.LogicalComponent component = org.polarsys.capella.core.data.la.LaFactory.eINSTANCE
                                                .createLogicalComponent();
                                        component.setName(name);
                                        mainLC.getOwnedLogicalComponents().add(component);

                                        org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                                .createPart();
                                        part.setName(name);
                                        part.setAbstractType(component);
                                        mainLC.getOwnedFeatures().add(part);

                                        result[0] = "SUCCESS: Created Logical Component and Part '" + name
                                                + "' inside '"
                                                + mainLC.getName() + "'.";
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    try {
                        org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot()
                                .refreshLocal(org.eclipse.core.resources.IResource.DEPTH_INFINITE, null);
                    } catch (Exception re) {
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

    public String createPhysicalComponent(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Physical Component") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                            .findPhysicalArchitecture(project);
                                    if (pa != null) {
                                        org.polarsys.capella.core.data.pa.PhysicalComponent component = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE
                                                .createPhysicalComponent();
                                        component.setName(name);
                                        component.setNature(
                                                org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR);

                                        org.polarsys.capella.core.data.pa.PhysicalComponentPkg pkg = ModelHelper
                                                .getOrCreatePhysicalPkg(pa);
                                        pkg.getOwnedPhysicalComponents().add(component);

                                        org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                                .createPart();
                                        part.setName(name);
                                        part.setAbstractType(component);
                                        pkg.getOwnedParts().add(part);

                                        result[0] = "SUCCESS: Created Physical Component and Part '" + name + "'.";
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    try {
                        org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot()
                                .refreshLocal(org.eclipse.core.resources.IResource.DEPTH_INFINITE, null);
                    } catch (Exception re) {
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

    public String createSystemActor(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create System Actor") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa == null) {
                                        result[0] = "ERROR: System Analysis not found.";
                                        return;
                                    }

                                    // 1. Create/Get ActorPkg (as a SystemComponentPkg)
                                    org.polarsys.capella.core.data.ctx.SystemComponentPkg actorPkg = ModelHelper
                                            .getOrCreateSystemActorPkg(sa);

                                    // 2. Create the Semantic Element (Actor is a SystemComponent)
                                    org.polarsys.capella.core.data.ctx.SystemComponent actor = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                                            .createSystemComponent();
                                    actor.setName(name);
                                    actor.setActor(true); // Mark as Actor
                                    actorPkg.getOwnedSystemComponents().add(actor);

                                    // 3. Create the Part (Instance)
                                    org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPart();
                                    part.setName(name);
                                    part.setAbstractType(actor);
                                    actorPkg.getOwnedParts().add(part);

                                    result[0] = "SUCCESS: Created System Actor and Part '" + name + "'.";
                                }
                            });
                    session.save(new NullProgressMonitor());
                    refreshWorkspace();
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

    public String createSystemComponent(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create System Component") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa == null) {
                                        result[0] = "ERROR: System Analysis not found.";
                                        return;
                                    }
                                    org.polarsys.capella.core.data.ctx.SystemComponent mainSystem = (org.polarsys.capella.core.data.ctx.SystemComponent) sa
                                            .getSystem();
                                    if (mainSystem == null) {
                                        result[0] = "ERROR: Main System not found.";
                                        return;
                                    }

                                    // 1. Create the Semantic Element (Type)
                                    org.polarsys.capella.core.data.ctx.SystemComponent component = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                                            .createSystemComponent();
                                    component.setName(name);
                                    mainSystem.getOwnedSystemComponents().add(component);

                                    // 2. Create the Part (Instance) - REQUIRED for visibility in tree/diagrams
                                    org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPart();
                                    part.setName(name);
                                    part.setAbstractType(component);
                                    mainSystem.getOwnedFeatures().add(part);

                                    result[0] = "SUCCESS: Created System Component and Part '" + name + "'.";
                                }
                            });
                    session.save(new NullProgressMonitor());
                    // Force Eclipse workspace refresh
                    try {
                        org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot()
                                .refreshLocal(org.eclipse.core.resources.IResource.DEPTH_INFINITE, null);
                    } catch (Exception re) {
                        System.err.println("[JAVA] Refresh failed: " + re.getMessage());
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

    public String createSystemFunction(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create System Function") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa != null) {
                                        org.polarsys.capella.core.data.ctx.SystemFunction function = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                                                .createSystemFunction();
                                        function.setName(name);
                                        // Functions MUST be sub-functions of the Root System Function
                                        org.polarsys.capella.core.data.ctx.SystemFunction rootSF = ModelHelper
                                                .getRootSystemFunction(sa);
                                        rootSF.getOwnedFunctions().add(function);
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    refreshWorkspace();
                    result[0] = "SUCCESS: Created System Function '" + name + "'.";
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

    public String allocateSystemFunctionToSystemComponent(final String functionName, final String componentName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Allocate System Function") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa != null) {
                                        org.polarsys.capella.core.data.ctx.SystemFunction sf = ModelHelper
                                                .findSystemFunctionByName(sa, functionName);
                                        org.polarsys.capella.core.data.ctx.SystemComponent sc = ModelHelper
                                                .findSystemComponentByName(sa, componentName);

                                        if (sf != null && sc != null) {
                                            // Any SystemComponent in SA (System or Actor) is a valid allocation target
                                            org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                                    .createComponentFunctionalAllocation();
                                            alloc.setTargetElement(sf);
                                            alloc.setSourceElement(sc);
                                            sc.getOwnedFunctionalAllocation().add(alloc);
                                            result[0] = "SUCCESS: Allocated System Function '" + functionName
                                                    + "' to '" + componentName + "'.";
                                        } else {
                                            result[0] = "ERROR: Could not find "
                                                    + (sf == null ? "System Function '" + functionName + "'" : "")
                                                    + (sf == null && sc == null ? " or " : "")
                                                    + (sc == null ? "System Actor '" + componentName + "'" : "");
                                        }
                                    } else {
                                        result[0] = "ERROR: System Analysis layer not found.";
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    refreshWorkspace();
                    if (result[0] == null)
                        result[0] = "ERROR: Command did not execute.";
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: Exception during allocation: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String refreshOpenDiagrams() {
        org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
        if (session != null) {
            DiagramHelper.refreshAll(session);
            return "SUCCESS: Refresh triggered.";
        }
        return "ERROR: No active session.";
    }

    public String getModelInfo() {
        org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
        if (session == null)
            return "STATUS: No managed sessions found.";
        return "STATUS: Active session found: " + session.getID();
    }

    public String openSession(String projectName) {
        try {
            SessionHelper.openSession(projectName);
            return "SUCCESS: Session opened for " + projectName;
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String createCapellaProject(String projectName) {
        final String[] result = new String[1];
        runSafe(() -> {
            try {
                org.polarsys.capella.core.platform.sirius.ui.project.operations.ProjectSessionCreationHelper helper = new org.polarsys.capella.core.platform.sirius.ui.project.operations.ProjectSessionCreationHelper(
                        true, true);
                helper.createFullProject(projectName, null, java.util.Collections.emptyList(),
                        org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelection.getViewpoints("capella"),
                        new NullProgressMonitor());
                result[0] = "SUCCESS: Project '" + projectName + "' created.";
                refreshWorkspace();
            } catch (Exception e) {
                result[0] = "ERROR: " + e.getMessage();
            }
        });
        return result[0];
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
            runSafe(() -> {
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

    public String createNodePC(final String diagramName, final String parentNodeName, final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack()
                            .execute(new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Node PC") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                            .findPhysicalArchitecture(project);
                                    if (pa != null) {
                                        org.polarsys.capella.core.data.pa.PhysicalComponent component = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE
                                                .createPhysicalComponent();
                                        component.setName(name);
                                        component.setNature(
                                                org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE);

                                        org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                                .createPart();
                                        part.setAbstractType(component);
                                        part.setName(name);

                                        if (parentNodeName != null && !parentNodeName.trim().isEmpty()) {
                                            org.polarsys.capella.core.data.pa.PhysicalComponent parentNode = ModelHelper
                                                    .findPhysicalComponentByName(pa, parentNodeName);
                                            if (parentNode == null) {
                                                result[0] = "ERROR: Parent PC '" + parentNodeName + "' not found.";
                                                return;
                                            }
                                            parentNode.getOwnedPhysicalComponents().add(component);
                                            parentNode.getOwnedFeatures().add(part);
                                            result[0] = "SUCCESS: Created Node PC '" + name + "' inside '"
                                                    + parentNodeName
                                                    + "' on diagram '" + diagramName + "'.";
                                        } else {
                                            org.polarsys.capella.core.data.pa.PhysicalComponentPkg pkg = ModelHelper
                                                    .getOrCreatePhysicalPkg(pa);
                                            pkg.getOwnedPhysicalComponents().add(component);
                                            pkg.getOwnedParts().add(part);
                                            result[0] = "SUCCESS: Created Node PC '" + name
                                                    + "' at root level on diagram '"
                                                    + diagramName + "'.";
                                        }

                                        DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    refreshWorkspace();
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

    public String createBehaviourNodePC(final String diagramName, final String parentNodeName, final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Behavior Node PC") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                            .findPhysicalArchitecture(project);
                                    if (pa != null) {
                                        org.polarsys.capella.core.data.pa.PhysicalComponent parentNode = ModelHelper
                                                .findPhysicalComponentByName(pa, parentNodeName);
                                        if (parentNode == null) {
                                            result[0] = "ERROR: Parent Node PC '" + parentNodeName + "' not found.";
                                            return;
                                        }

                                        org.polarsys.capella.core.data.pa.PhysicalComponent component = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE
                                                .createPhysicalComponent();
                                        component.setName(name);
                                        component.setNature(
                                                org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR);

                                        parentNode.getOwnedPhysicalComponents().add(component);

                                        org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                                .createPart();
                                        part.setAbstractType(component);
                                        part.setName(name);
                                        parentNode.getOwnedFeatures().add(part);

                                        // 3. Create View on Diagram
                                        DiagramServices.createContainer(session, diagramName, part, "PAB_PC");

                                        result[0] = "SUCCESS: Created Behaviour Node PC '" + name + "' inside '"
                                                + parentNodeName
                                                + "' and added to diagram '" + diagramName + "'.";
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    refreshWorkspace();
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

    public String createPhysicalArchitectureBlank(String diagramName) {
        return createDiagram(diagramName, "Physical Architecture", "Physical Architecture Blank");
    }

    public String transitionSystemFunctionToLogical(final String systemFunctionName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);
                    if (sa == null) {
                        result[0] = "ERROR: System Analysis layer not found.";
                        return;
                    }

                    org.polarsys.capella.core.data.fa.AbstractFunction sf = ModelHelper.findSystemFunctionByName(sa,
                            systemFunctionName);
                    if (sf == null) {
                        result[0] = "ERROR: System Function '" + systemFunctionName + "' not found.";
                        return;
                    }

                    org.polarsys.capella.common.ef.command.ICommand transitionCmd = org.polarsys.capella.core.transition.system.topdown.commands.TransitionCommandHelper
                            .getInstance().getFunctionalTransitionCommand(
                                    java.util.Collections.singletonList(sf),
                                    new org.eclipse.core.runtime.NullProgressMonitor());

                    if (transitionCmd == null) {
                        result[0] = "ERROR: Transition command was null.";
                        return;
                    }

                    org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance()
                            .getExecutionManager(session.getTransactionalEditingDomain());

                    em.execute(transitionCmd);
                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    refreshWorkspace();
                    result[0] = "SUCCESS: Transitioned System Function '" + systemFunctionName
                            + "' to Logical Architecture.";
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

    public String transitionSystemActorToLogical(final String actorName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack()
                            .execute(new org.eclipse.emf.transaction.RecordingCommand(domain, "Transition Actor") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa == null) {
                                        result[0] = "ERROR: System Analysis layer not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.ctx.SystemComponent actor = ModelHelper
                                            .findSystemComponentByName(sa, actorName);
                                    if (actor == null || !actor.isActor()) {
                                        result[0] = "ERROR: System Actor '" + actorName + "' not found.";
                                        return;
                                    }

                                    org.polarsys.capella.common.ef.command.ICommand transitionCmd = org.polarsys.capella.core.transition.system.topdown.commands.TransitionCommandHelper
                                            .getInstance().getActorTransitionCommand(
                                                    java.util.Collections.singletonList(actor),
                                                    new org.eclipse.core.runtime.NullProgressMonitor());

                                    if (transitionCmd != null) {
                                        transitionCmd.run();
                                        result[0] = "SUCCESS: Transitioned System Actor '" + actorName
                                                + "' to Logical Architecture.";
                                    } else {
                                        result[0] = "ERROR: Transition command was null.";
                                    }
                                }
                            });
                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    refreshWorkspace();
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
            runSafe(() -> {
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
            runSafe(() -> {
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

    /**
     * Force-refreshes a SAB/LAB/PAB diagram using Sirius DialectManager.
     * This reveals any newly allocated functions inside their component containers.
     */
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

    /**
     * Lists all Logical Functions under the Logical Architecture.
     * Use this to verify that transition_system_function actually created LA
     * functions.
     */
    public String listLogicalFunctions() {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
            org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper.findLogicalArchitecture(project);
            if (la == null)
                return "ERROR: Logical Architecture not found.";

            StringBuilder sb = new StringBuilder("Logical Functions:\n");
            collectLogicalFunctions(la.getContainedLogicalFunctionPkg(), sb, "  ");
            return sb.toString();
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    private void collectLogicalFunctions(org.polarsys.capella.core.data.la.LogicalFunctionPkg pkg,
            StringBuilder sb, String indent) {
        if (pkg == null)
            return;
        for (org.polarsys.capella.core.data.la.LogicalFunction lf : pkg.getOwnedLogicalFunctions()) {
            sb.append(indent).append("- ").append(lf.getName()).append("\n");
            // recurse into sub-functions
            for (org.polarsys.capella.core.data.fa.AbstractFunction sub : lf.getOwnedFunctions()) {
                sb.append(indent).append("  > ").append(sub.getName()).append("\n");
            }
        }
        for (org.polarsys.capella.core.data.la.LogicalFunctionPkg sub : pkg.getOwnedLogicalFunctionPkgs()) {
            collectLogicalFunctions(sub, sb, indent + "  ");
        }
    }

    /**
     * Allocates a Logical Function to a Logical Component.
     * This is the LA-layer equivalent of allocate_system_function.
     */
    public String allocateLogicalFunctionToLogicalComponent(final String functionName, final String componentName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Allocate Logical Function") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                                            .findLogicalArchitecture(project);
                                    if (la == null) {
                                        result[0] = "ERROR: Logical Architecture not found.";
                                        return;
                                    }

                                    // Find the logical function
                                    org.polarsys.capella.core.data.la.LogicalFunction lf = findLogicalFunctionByName(la,
                                            functionName);
                                    if (lf == null) {
                                        result[0] = "ERROR: Logical Function '" + functionName + "' not found.";
                                        return;
                                    }

                                    // Find the logical component
                                    org.polarsys.capella.core.data.la.LogicalComponent lc = ModelHelper
                                            .findLogicalComponentByName(la, componentName);
                                    if (lc == null) {
                                        result[0] = "ERROR: Logical Component '" + componentName + "' not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                            .createComponentFunctionalAllocation();
                                    alloc.setTargetElement(lf);
                                    alloc.setSourceElement(lc);
                                    lc.getOwnedFunctionalAllocation().add(alloc);
                                    result[0] = "SUCCESS: Allocated Logical Function '" + functionName
                                            + "' to Logical Component '" + componentName + "'.";
                                }
                            });
                    session.save(new NullProgressMonitor());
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

    private org.polarsys.capella.core.data.la.LogicalFunction findLogicalFunctionByName(
            org.polarsys.capella.core.data.la.LogicalArchitecture la, String name) {
        return findLFRecursive(la.getContainedLogicalFunctionPkg(), name);
    }

    private org.polarsys.capella.core.data.la.LogicalFunction findLFRecursive(
            org.polarsys.capella.core.data.la.LogicalFunctionPkg pkg, String name) {
        if (pkg == null)
            return null;
        for (org.polarsys.capella.core.data.la.LogicalFunction lf : pkg.getOwnedLogicalFunctions()) {
            if (name.equals(lf.getName()))
                return lf;
            // check sub-functions
            for (org.polarsys.capella.core.data.fa.AbstractFunction sub : lf.getOwnedFunctions()) {
                if (sub instanceof org.polarsys.capella.core.data.la.LogicalFunction
                        && name.equals(sub.getName())) {
                    return (org.polarsys.capella.core.data.la.LogicalFunction) sub;
                }
            }
        }
        for (org.polarsys.capella.core.data.la.LogicalFunctionPkg sub : pkg.getOwnedLogicalFunctionPkgs()) {
            org.polarsys.capella.core.data.la.LogicalFunction found = findLFRecursive(sub, name);
            if (found != null)
                return found;
        }
        return null;
    }

    private void refreshWorkspace() {
        try {
            org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot()
                    .refreshLocal(org.eclipse.core.resources.IResource.DEPTH_INFINITE, null);
        } catch (Exception e) {
            System.err.println("[JAVA] Refresh failed: " + e.getMessage());
        }
    }

    // =========================================================================
    // PHASE 1 — "WIRING" METHODS
    // =========================================================================

    /**
     * Creates a FunctionalExchange (green data-flow arrow) between two functions.
     * Searches both System Analysis and Logical Architecture layers by name.
     * Also supports Actor functions (actors are SystemComponents with
     * isActor=true).
     *
     * @param sourceFunctionName Name of the source function (where data comes from)
     * @param targetFunctionName Name of the target function (where data goes to)
     * @param exchangeName       Display name of the exchange (e.g. "user target
     *                           obj")
     */
    public String createFunctionalExchange(final String sourceFunctionName,
            final String targetFunctionName, final String exchangeName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Functional Exchange") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);

                                    // Find source and target functions across SA and LA layers
                                    org.polarsys.capella.core.data.fa.AbstractFunction sourceFunc = ModelHelper
                                            .findAbstractFunctionInProject(project, sourceFunctionName);
                                    org.polarsys.capella.core.data.fa.AbstractFunction targetFunc = ModelHelper
                                            .findAbstractFunctionInProject(project, targetFunctionName);

                                    if (sourceFunc == null) {
                                        result[0] = "ERROR: Source function '" + sourceFunctionName + "' not found.";
                                        return;
                                    }
                                    if (targetFunc == null) {
                                        result[0] = "ERROR: Target function '" + targetFunctionName + "' not found.";
                                        return;
                                    }

                                    // Create output port on source, input port on target
                                    org.polarsys.capella.core.data.fa.FunctionOutputPort fop = ModelHelper
                                            .getOrCreateFunctionOutputPort(sourceFunc,
                                                    "out_" + sourceFunctionName);
                                    org.polarsys.capella.core.data.fa.FunctionInputPort fip = ModelHelper
                                            .getOrCreateFunctionInputPort(targetFunc,
                                                    "in_" + targetFunctionName);

                                    // Create the FunctionalExchange
                                    org.polarsys.capella.core.data.fa.FunctionalExchange fe = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                            .createFunctionalExchange();
                                    fe.setName(exchangeName);
                                    fe.setSource(fop);
                                    fe.setTarget(fip); // Attach the exchange to a suitable parent function
                                    org.eclipse.emf.ecore.EObject parent = sourceFunc.eContainer();
                                    if (parent instanceof org.polarsys.capella.core.data.fa.AbstractFunction) {
                                        ((org.polarsys.capella.core.data.fa.AbstractFunction) parent)
                                                .getOwnedFunctionalExchanges().add(fe);
                                    } else {
                                        // Fallback to Architecture root function
                                        org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                                .findSystemAnalysis(project);
                                        org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                                                .findLogicalArchitecture(project);
                                        if (sourceFunc instanceof org.polarsys.capella.core.data.la.LogicalFunction
                                                && la != null) {
                                            org.polarsys.capella.core.data.la.LogicalFunctionPkg pkg = (org.polarsys.capella.core.data.la.LogicalFunctionPkg) la
                                                    .getOwnedFunctionPkg();
                                            if (pkg != null && !pkg.getOwnedLogicalFunctions().isEmpty()) {
                                                pkg.getOwnedLogicalFunctions().get(0).getOwnedFunctionalExchanges()
                                                        .add(fe);
                                            }
                                        } else if (sa != null) {
                                            ModelHelper.getRootSystemFunction(sa).getOwnedFunctionalExchanges().add(fe);
                                        }
                                    }

                                    // VISUALIZATION: Add the arrow to diagrams
                                    for (org.eclipse.sirius.viewpoint.DRepresentation rep : org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                                            .getAllRepresentations(session)) {
                                        if (rep instanceof org.eclipse.sirius.diagram.DDiagram
                                                && (rep.getName().contains("SAB") || rep.getName().contains("LAB"))) {
                                            try {
                                                // FIXED ARGUMENT ORDER: source, target, exchange
                                                DiagramServices.createEdge(session, rep.getName(), fop, fip, fe,
                                                        "Functional Exchange");
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    }

                                    result[0] = "SUCCESS: Created FunctionalExchange '" + exchangeName
                                            + "' and added to diagrams.";
                                }
                            });
                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    refreshWorkspace();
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

    /**
     * Creates a ComponentExchange (blue communication arrow) between two
     * components.
     * Searches System Analysis and Logical Architecture layers by name.
     * Supports Actor-to-System and Component-to-Component connections.
     *
     * @param sourceComponentName Name of the source component
     * @param targetComponentName Name of the target component
     * @param exchangeName        Display name of the component exchange
     */
    public String createComponentExchange(final String sourceComponentName,
            final String targetComponentName, final String exchangeName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Component Exchange") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);

                                    // Try SA and LA layers
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                                            .findLogicalArchitecture(project);

                                    org.polarsys.capella.core.data.cs.Component srcComp = null;
                                    org.polarsys.capella.core.data.cs.Component tgtComp = null;

                                    if (sa != null) {
                                        srcComp = ModelHelper.findSystemComponentByName(sa, sourceComponentName);
                                        tgtComp = ModelHelper.findSystemComponentByName(sa, targetComponentName);
                                    }
                                    if (srcComp == null && la != null) {
                                        srcComp = ModelHelper.findLogicalComponentByName(la, sourceComponentName);
                                    }
                                    if (tgtComp == null && la != null) {
                                        tgtComp = ModelHelper.findLogicalComponentByName(la, targetComponentName);
                                    }

                                    if (srcComp == null) {
                                        result[0] = "ERROR: Source component '" + sourceComponentName + "' not found.";
                                        return;
                                    }
                                    if (tgtComp == null) {
                                        result[0] = "ERROR: Target component '" + targetComponentName + "' not found.";
                                        return;
                                    }

                                    // Create ports (Use fa package for ComponentPort)
                                    org.polarsys.capella.core.data.fa.ComponentPort srcPort = ModelHelper
                                            .getOrCreateComponentPort(srcComp,
                                                    "port_out_" + sourceComponentName,
                                                    org.polarsys.capella.core.data.fa.ComponentPortKind.FLOW);
                                    org.polarsys.capella.core.data.fa.ComponentPort tgtPort = ModelHelper
                                            .getOrCreateComponentPort(tgtComp,
                                                    "port_in_" + targetComponentName,
                                                    org.polarsys.capella.core.data.fa.ComponentPortKind.FLOW);

                                    // Create ComponentExchange
                                    org.polarsys.capella.core.data.fa.ComponentExchange ce = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                            .createComponentExchange();
                                    ce.setName(exchangeName);
                                    ce.setSource(srcPort);
                                    ce.setTarget(tgtPort);

                                    // Add to parent component
                                    srcComp.getOwnedComponentExchanges().add(ce);

                                    // VISUALIZATION: Add the arrow to diagrams
                                    String diagramType = (srcComp instanceof org.polarsys.capella.core.data.ctx.SystemComponent)
                                            ? "System Architecture Blank"
                                            : "Logical Architecture Blank";
                                    for (org.eclipse.sirius.viewpoint.DRepresentation rep : org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                                            .getAllRepresentations(session)) {
                                        if (rep instanceof org.eclipse.sirius.diagram.DDiagram
                                                && (rep.getName().contains("SAB") || rep.getName().contains("LAB")
                                                        || rep.getName().contains(diagramType))) {
                                            try {
                                                // FIXED ARGUMENT ORDER: source, target, exchange
                                                DiagramServices.createEdge(session, rep.getName(), srcPort, tgtPort, ce,
                                                        "Component Exchange");
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    }

                                    result[0] = "SUCCESS: Created ComponentExchange '" + exchangeName
                                            + "' and added to diagrams.";
                                }
                            });
                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    refreshWorkspace();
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

    /**
     * Creates a PhysicalLink (red hardware wire) between two Node PCs in the PAB.
     *
     * @param sourceNodeName Name of the source Node PC
     * @param targetNodeName Name of the target Node PC
     * @param linkName       Display name of the physical link (e.g. "CAN Bus")
     */
    public String createPhysicalLink(final String sourceNodeName,
            final String targetNodeName, final String linkName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Physical Link") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                            .findPhysicalArchitecture(project);
                                    if (pa == null) {
                                        result[0] = "ERROR: Physical Architecture not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.pa.PhysicalComponent srcNode = ModelHelper
                                            .findPhysicalComponentByName(pa, sourceNodeName);
                                    org.polarsys.capella.core.data.pa.PhysicalComponent tgtNode = ModelHelper
                                            .findPhysicalComponentByName(pa, targetNodeName);

                                    if (srcNode == null) {
                                        result[0] = "ERROR: Source Node PC '" + sourceNodeName + "' not found.";
                                        return;
                                    }
                                    if (tgtNode == null) {
                                        result[0] = "ERROR: Target Node PC '" + targetNodeName + "' not found.";
                                        return;
                                    }

                                    // Create PhysicalPorts (implement AbstractPhysicalLinkEnd)
                                    org.polarsys.capella.core.data.cs.PhysicalPort srcPort = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPhysicalPort();
                                    srcPort.setName("port_out_" + sourceNodeName);
                                    srcNode.getOwnedFeatures().add(srcPort);

                                    org.polarsys.capella.core.data.cs.PhysicalPort tgtPort = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPhysicalPort();
                                    tgtPort.setName("port_in_" + targetNodeName);
                                    tgtNode.getOwnedFeatures().add(tgtPort);

                                    // Create the PhysicalLink (In Capella 6, PhysicalLink is in CS)
                                    org.polarsys.capella.core.data.cs.PhysicalLink link = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPhysicalLink();
                                    link.setName(linkName);
                                    link.getLinkEnds().add(srcPort);
                                    link.getLinkEnds().add(tgtPort);

                                    // PhysicalLinks on a PhysicalComponent are owned at the component level
                                    srcNode.getOwnedPhysicalLinks().add(link);

                                    // VISUALIZATION: Add the arrow to diagrams
                                    for (org.eclipse.sirius.viewpoint.DRepresentation rep : org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                                            .getAllRepresentations(session)) {
                                        if (rep instanceof org.eclipse.sirius.diagram.DDiagram
                                                && rep.getName().contains("PAB")) {
                                            try {
                                                // FIXED ARGUMENT ORDER: source, target, exchange
                                                DiagramServices.createEdge(session, rep.getName(), srcPort, tgtPort,
                                                        link, "Physical Link");
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    }

                                    result[0] = "SUCCESS: Created PhysicalLink '" + linkName
                                            + "' and added to diagrams.";
                                }
                            });
                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    refreshWorkspace();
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

    /**
     * Transitions ALL elements from one Capella layer to the next in a single
     * operation.
     * Supported directions: "SA_TO_LA" (System Analysis to Logical Architecture)
     * "LA_TO_PA" (Logical Architecture to Physical Architecture)
     *
     * @param direction "SA_TO_LA" or "LA_TO_PA"
     */
    public String transitionEntireLayer(final String direction) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);

                    if ("SA_TO_LA".equalsIgnoreCase(direction)) {
                        org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);
                        if (sa == null) {
                            result[0] = "ERROR: System Analysis not found.";
                            return;
                        }

                        // Collect all system functions
                        java.util.List<org.polarsys.capella.core.data.fa.AbstractFunction> allFunctions = new java.util.ArrayList<>();
                        org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> it = sa.eAllContents();
                        while (it.hasNext()) {
                            org.eclipse.emf.ecore.EObject obj = it.next();
                            if (obj instanceof org.polarsys.capella.core.data.ctx.SystemFunction) {
                                org.polarsys.capella.core.data.ctx.SystemFunction sf = (org.polarsys.capella.core.data.ctx.SystemFunction) obj;
                                if (sf.eContainer() instanceof org.polarsys.capella.core.data.fa.AbstractFunction) {
                                    allFunctions.add(sf);
                                }
                            }
                        }

                        // Collect all system actors
                        java.util.List<org.polarsys.capella.core.data.ctx.SystemComponent> allActors = new java.util.ArrayList<>();
                        it = sa.eAllContents();
                        while (it.hasNext()) {
                            org.eclipse.emf.ecore.EObject obj = it.next();
                            if (obj instanceof org.polarsys.capella.core.data.ctx.SystemComponent) {
                                org.polarsys.capella.core.data.ctx.SystemComponent sc = (org.polarsys.capella.core.data.ctx.SystemComponent) obj;
                                if (sc.isActor())
                                    allActors.add(sc);
                            }
                        }

                        org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                                .getInstance()
                                .getExecutionManager(session.getTransactionalEditingDomain());

                        int transitioned = 0;
                        org.eclipse.core.runtime.IProgressMonitor monitor = new org.eclipse.core.runtime.NullProgressMonitor();

                        // Transition functions
                        if (!allFunctions.isEmpty()) {
                            org.polarsys.capella.common.ef.command.ICommand fnCmd = org.polarsys.capella.core.transition.system.topdown.commands.TransitionCommandHelper
                                    .getInstance().getFunctionalTransitionCommand(allFunctions, monitor);
                            if (fnCmd != null) {
                                em.execute(fnCmd);
                                transitioned += allFunctions.size();
                            }
                        }

                        // Transition actors
                        if (!allActors.isEmpty()) {
                            org.polarsys.capella.common.ef.command.ICommand actorCmd = org.polarsys.capella.core.transition.system.topdown.commands.TransitionCommandHelper
                                    .getInstance().getActorTransitionCommand(allActors, monitor);
                            if (actorCmd != null) {
                                em.execute(actorCmd);
                                transitioned += allActors.size();
                            }
                        }

                        session.save(monitor);
                        refreshWorkspace();
                        result[0] = "SUCCESS: Transitioned " + transitioned
                                + " elements from System Analysis to Logical Architecture.";

                    } else if ("LA_TO_PA".equalsIgnoreCase(direction)) {
                        org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                                .findLogicalArchitecture(project);
                        if (la == null) {
                            result[0] = "ERROR: Logical Architecture not found.";
                            return;
                        }

                        java.util.List<org.polarsys.capella.core.data.la.LogicalComponent> allLCs = new java.util.ArrayList<>();
                        org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> it = la.eAllContents();
                        while (it.hasNext()) {
                            org.eclipse.emf.ecore.EObject obj = it.next();
                            if (obj instanceof org.polarsys.capella.core.data.la.LogicalComponent) {
                                org.polarsys.capella.core.data.la.LogicalComponent lc = (org.polarsys.capella.core.data.la.LogicalComponent) obj;
                                if (!lc.isActor())
                                    allLCs.add(lc);
                            }
                        }

                        org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                                .getInstance()
                                .getExecutionManager(session.getTransactionalEditingDomain());

                        org.eclipse.core.runtime.IProgressMonitor monitor = new org.eclipse.core.runtime.NullProgressMonitor();
                        if (!allLCs.isEmpty()) {
                            org.polarsys.capella.common.ef.command.ICommand lcCmd = org.polarsys.capella.core.transition.system.topdown.commands.TransitionCommandHelper
                                    .getInstance().getLC2PCTransitionCommand(allLCs, monitor);
                            if (lcCmd != null) {
                                em.execute(lcCmd);
                            }
                        }
                        session.save(monitor);
                        refreshWorkspace();
                        result[0] = "SUCCESS: Transitioned " + allLCs.size()
                                + " Logical Components to Physical Architecture.";

                    } else {
                        result[0] = "ERROR: Unknown direction '" + direction
                                + "'. Use 'SA_TO_LA' or 'LA_TO_PA'.";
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

    /**
     * Allocates a FunctionalExchange to a ComponentExchange.
     * This creates the semantic link: "this data flow travels over this
     * communication path."
     *
     * @param functionalExchangeName Name of the FunctionalExchange to allocate
     * @param componentExchangeName  Name of the ComponentExchange to allocate it to
     */
    public String allocateFunctionalExchangeToComponentExchange(final String functionalExchangeName,
            final String componentExchangeName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Allocate FE to CE") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);

                                    // Find the FunctionalExchange by name across all layers
                                    org.polarsys.capella.core.data.fa.FunctionalExchange fe = null;
                                    org.polarsys.capella.core.data.fa.ComponentExchange ce = null;

                                    org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> it = project
                                            .eAllContents();
                                    while (it.hasNext()) {
                                        org.eclipse.emf.ecore.EObject obj = it.next();
                                        if (obj instanceof org.polarsys.capella.core.data.fa.FunctionalExchange) {
                                            org.polarsys.capella.core.data.fa.FunctionalExchange candidate = (org.polarsys.capella.core.data.fa.FunctionalExchange) obj;
                                            if (functionalExchangeName.equals(candidate.getName()))
                                                fe = candidate;
                                        }
                                        if (obj instanceof org.polarsys.capella.core.data.fa.ComponentExchange) {
                                            org.polarsys.capella.core.data.fa.ComponentExchange candidate = (org.polarsys.capella.core.data.fa.ComponentExchange) obj;
                                            if (componentExchangeName.equals(candidate.getName()))
                                                ce = candidate;
                                        }
                                        if (fe != null && ce != null)
                                            break;
                                    }

                                    if (fe == null) {
                                        result[0] = "ERROR: FunctionalExchange '" + functionalExchangeName
                                                + "' not found.";
                                        return;
                                    }
                                    if (ce == null) {
                                        result[0] = "ERROR: ComponentExchange '" + componentExchangeName
                                                + "' not found.";
                                        return;
                                    }

                                    // Create the allocation link
                                    org.polarsys.capella.core.data.fa.ComponentExchangeFunctionalExchangeAllocation alloc = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                            .createComponentExchangeFunctionalExchangeAllocation();
                                    alloc.setTargetElement(fe);
                                    alloc.setSourceElement(ce);
                                    ce.getOwnedComponentExchangeFunctionalExchangeAllocations().add(alloc);

                                    result[0] = "SUCCESS: Allocated FunctionalExchange '" + functionalExchangeName
                                            + "' to ComponentExchange '" + componentExchangeName + "'.";
                                }
                            });
                    session.save(new NullProgressMonitor());
                    refreshWorkspace();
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

    /**
     * Deploys (moves) a Behavior PC inside a Node PC in the Physical Architecture.
     * This represents allocating software to hardware in the ARCADIA PA layer.
     *
     * @param behaviorPcName Name of the Behavior PC (software component)
     * @param nodePcName     Name of the Node PC (hardware board) to deploy onto
     */
    public String deployBehaviorPcToNodePc(final String behaviorPcName, final String nodePcName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Deploy Behavior PC") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                            .findPhysicalArchitecture(project);
                                    if (pa == null) {
                                        result[0] = "ERROR: Physical Architecture not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.pa.PhysicalComponent behaviorPc = ModelHelper
                                            .findBehaviorPhysicalComponentByName(pa, behaviorPcName);
                                    org.polarsys.capella.core.data.pa.PhysicalComponent nodePc = ModelHelper
                                            .findNodePhysicalComponentByName(pa, nodePcName);

                                    if (behaviorPc == null) {
                                        behaviorPc = ModelHelper.findPhysicalComponentByName(pa, behaviorPcName);
                                    }

                                    if (behaviorPc == null) {
                                        result[0] = "ERROR: Behavior PC '" + behaviorPcName + "' not found.";
                                        return;
                                    }
                                    if (nodePc == null) {
                                        result[0] = "ERROR: Node PC '" + nodePcName + "' not found.";
                                        return;
                                    }

                                    // Find or create the behavior PC's representative Part
                                    org.polarsys.capella.core.data.cs.Part behaviorPart = null;
                                    if (!behaviorPc.getRepresentingParts().isEmpty()) {
                                        behaviorPart = behaviorPc.getRepresentingParts().get(0);
                                    }
                                    if (behaviorPart == null) {
                                        behaviorPart = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                                .createPart();
                                        behaviorPart.setName(behaviorPcName);
                                        behaviorPart.setAbstractType(behaviorPc);
                                        behaviorPc.getOwnedFeatures().add(behaviorPart);
                                    }

                                    // In Capella 6, deployment is modelled as a PartDeploymentLink owned by the
                                    // node component
                                    org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink deployment = org.polarsys.capella.core.data.pa.deployment.DeploymentFactory.eINSTANCE
                                            .createPartDeploymentLink();

                                    // Set the element to be deployed
                                    deployment.setDeployedElement(behaviorPart);

                                    // Add to node component's owned deployments
                                    nodePc.getOwnedDeploymentLinks().add(deployment);

                                    result[0] = "SUCCESS: Deployed Behavior PC '" + behaviorPcName + "' onto Node PC '"
                                            + nodePcName + "'.";
                                }
                            });
                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    refreshWorkspace();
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
