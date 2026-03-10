package org.capella.mcp.hands;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.ui.PlatformUI;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.resources.IResource;

/**
 * Entry point exposed to Python via Py4J.
 * Delegates work to specialized helper classes.
 */
public class CapellaEntryPoint {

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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
                                            org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                                    .createComponentFunctionalAllocation();
                                            alloc.setTargetElement(sf);
                                            alloc.setSourceElement(sc);
                                            sc.getOwnedFunctionalAllocation().add(alloc);
                                            result[0] = "SUCCESS: Allocated System Function '" + functionName
                                                    + "' to System Component '" + componentName + "'.";
                                        } else {
                                            result[0] = "ERROR: Could not find "
                                                    + (sf == null ? "System Function '" + functionName + "'" : "")
                                                    + (sf == null && sc == null ? " or " : "")
                                                    + (sc == null ? "System Component '" + componentName + "'" : "");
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
        PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                            .findLogicalArchitecture(project);

                    if (la == null) {
                        result[0] = "ERROR: Logical Architecture layer not found.";
                        return;
                    }

                    org.eclipse.emf.ecore.EObject targetRoot = ModelHelper.getOrCreateLogicalPkg(la);

                    org.eclipse.sirius.viewpoint.description.RepresentationDescription desc = DiagramHelper
                            .findDescription(session, targetRoot, "Logical Architecture Blank");

                    if (desc == null) {
                        SessionHelper.activateViewpoint(session, "Logical Architecture");
                        desc = DiagramHelper.findDescription(session, targetRoot, "Logical Architecture Blank");
                    }

                    if (desc == null) {
                        result[0] = "ERROR: Could not find 'Logical Architecture Blank' description.";
                        return;
                    }

                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = desc;
                    final org.eclipse.emf.ecore.EObject finalRoot = targetRoot;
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
                                    DiagramServices.unsynchronize(diagramObj);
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
                                        session, diagramName, rootSemantic, "LAB Logical Component");
                                if (rootDE == null) {
                                    rootDE = DiagramServices.createContainer(session, diagramName, rootSemantic,
                                            "Logical Component");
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
                                            org.eclipse.emf.ecore.EObject parentSemantic = rootSemantic;

                                            if (partToInsert != null) {
                                                targetDE = DiagramServices.createContainerNested(session,
                                                        diagramName, parentSemantic,
                                                        partToInsert, "LAB Logical Component");
                                                if (targetDE == null) {
                                                    targetDE = DiagramServices.createContainerNested(session,
                                                            diagramName, parentSemantic,
                                                            partToInsert, "Logical Component");
                                                }
                                            } else {
                                                targetDE = DiagramServices.createContainerNested(session,
                                                        diagramName, parentSemantic,
                                                        targetComp, "LAB Logical Component");
                                                if (targetDE == null) {
                                                    targetDE = DiagramServices.createContainerNested(session,
                                                            diagramName, parentSemantic,
                                                            targetComp, "Logical Component");
                                                }
                                            }

                                            if (targetDE != null) {
                                                createdElements.add(targetDE);

                                                // STEP 3: Insert allocated functions nested inside THIS component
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
                                }

                                // FORCE VISIBILITY
                                for (org.eclipse.sirius.diagram.DDiagramElement de : createdElements) {
                                    if (de != null)
                                        de.setVisible(true);
                                }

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

                    // Refresh and open diagram OUTSIDE the transaction so GMF layout engine runs
                    org.eclipse.sirius.diagram.DDiagram labDiagram = DiagramServices.getAbstractDDiagram(session,
                            diagramName);
                    if (labDiagram != null && result[0] != null && result[0].startsWith("SUCCESS")) {
                        org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(labDiagram,
                                new NullProgressMonitor());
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);

                    if (sa == null) {
                        result[0] = "ERROR: System Analysis layer not found.";
                        return;
                    }

                    org.eclipse.emf.ecore.EObject targetRoot = ModelHelper.getOrCreateSystemComponentPkg(sa);

                    org.eclipse.sirius.viewpoint.description.RepresentationDescription desc = DiagramHelper
                            .findDescription(session, targetRoot, "System Architecture Blank");

                    if (desc == null) {
                        SessionHelper.activateViewpoint(session, "System Analysis");
                        desc = DiagramHelper.findDescription(session, targetRoot, "System Architecture Blank");
                    }

                    if (desc == null) {
                        result[0] = "ERROR: Could not find 'System Architecture Blank' description.";
                        return;
                    }

                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = desc;
                    final org.eclipse.emf.ecore.EObject finalRoot = targetRoot;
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
                                // CRITICAL: Turn off Sirius synchronization so manually-added elements persist
                                org.eclipse.sirius.diagram.DDiagram diagramObj = DiagramServices
                                        .getAbstractDDiagram(session, diagramName);
                                if (diagramObj != null) {
                                    DiagramServices.unsynchronize(diagramObj);
                                }

                                org.polarsys.capella.core.data.ctx.SystemComponent targetComp = ModelHelper
                                        .findSystemComponentByName(sa, targetComponentName);
                                if (targetComp == null) {
                                    result[0] = "ERROR: Component not found: " + targetComponentName;
                                    return;
                                }
                                org.polarsys.capella.core.data.cs.Part partToInsert = targetComp.getRepresentingParts()
                                        .isEmpty() ? null
                                                : targetComp.getRepresentingParts().get(0);

                                org.polarsys.capella.core.data.ctx.SystemComponent mainSystem = (org.polarsys.capella.core.data.ctx.SystemComponent) sa
                                        .getSystem();
                                org.eclipse.emf.ecore.EObject parentSemantic = mainSystem;
                                if (!mainSystem.getRepresentingParts().isEmpty()) {
                                    parentSemantic = mainSystem.getRepresentingParts().get(0);
                                }

                                // Place target component on canvas inside root System
                                java.util.List<org.eclipse.sirius.diagram.DDiagramElement> createdElements = new java.util.ArrayList<>();

                                // Place allocated functions directly into the ROOT SYSTEM for SAB visibility
                                for (org.polarsys.capella.core.data.fa.AbstractFunction f : targetComp
                                        .getAllocatedFunctions()) {
                                    createdElements.add(DiagramServices.createNodeNested(session, diagramName,
                                            parentSemantic, f, "CA System Function"));
                                }

                                // FORCE VISIBILITY AFTER REFRESH
                                for (org.eclipse.sirius.diagram.DDiagramElement de : createdElements) {
                                    if (de != null)
                                        de.setVisible(true);
                                }

                                DiagramServices.forceRefreshDiagram(session, diagramName);
                                session.save(new NullProgressMonitor());
                                result[0] = "SUCCESS: Created SAB diagram '" + diagramName
                                        + "' with component '" + targetComponentName + "'.";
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

    private String createDiagram(String diagramName, String viewpointName, String representationName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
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
}
