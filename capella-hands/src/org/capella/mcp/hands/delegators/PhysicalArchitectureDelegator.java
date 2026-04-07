package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.*;

import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.ui.PlatformUI;

public class PhysicalArchitectureDelegator {

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static boolean addToEListFeatureIfPresent(org.eclipse.emf.ecore.EObject owner, String featureName,
            org.eclipse.emf.ecore.EObject value) {
        if (owner == null || value == null)
            return false;
        org.eclipse.emf.ecore.EStructuralFeature f = owner.eClass().getEStructuralFeature(featureName);
        if (f == null)
            return false;
        try {
            Object cur = owner.eGet(f);
            if (cur instanceof org.eclipse.emf.common.util.EList) {
                ((org.eclipse.emf.common.util.EList) cur).add(value);
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    public String createPhysicalComponent(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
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

    public String createPhysicalActor(final String name, final String logicalActorName, final String diagramName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Physical Actor") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                            .findPhysicalArchitecture(project);
                                    org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                                            .findLogicalArchitecture(project);
                                    if (pa == null) {
                                        result[0] = "ERROR: Physical Architecture not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.pa.PhysicalComponent actor = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE
                                            .createPhysicalComponent();
                                    actor.setName(name);
                                    actor.setActor(true);
                                    actor.setNature(org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR);

                                    org.polarsys.capella.core.data.pa.PhysicalComponentPkg pkg = ModelHelper
                                            .getOrCreatePhysicalPkg(pa);
                                    pkg.getOwnedPhysicalComponents().add(actor);

                                    org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPart();
                                    part.setName(name);
                                    part.setAbstractType(actor);
                                    pkg.getOwnedParts().add(part);

                                    // ARCADIA traceability: PA Actor realizes LA Actor when provided.
                                    if (logicalActorName != null && !logicalActorName.trim().isEmpty() && la != null) {
                                        org.polarsys.capella.core.data.la.LogicalComponent laActor = ModelHelper
                                                .findLogicalComponentByName(la, logicalActorName);
                                        if (laActor != null && laActor.isActor()) {
                                            addToEListFeatureIfPresent(actor, "realizedLogicalActors", laActor);
                                            addToEListFeatureIfPresent(actor, "realizedComponents", laActor);
                                        }
                                    }

                                    if (diagramName != null && !diagramName.trim().isEmpty()) {
                                        // Reuse generic PAB container mapping for actor display.
                                        DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
                                    }

                                    result[0] = "SUCCESS: Created Physical Actor '" + name + "'"
                                            + ((logicalActorName != null && !logicalActorName.trim().isEmpty())
                                                    ? " realizing Logical Actor '" + logicalActorName + "'" : "")
                                            + ((diagramName != null && !diagramName.trim().isEmpty())
                                                    ? " and added to PAB '" + diagramName + "'" : "")
                                            + ".";
                                }
                            });
                    session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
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
            ExecutionHelper.runSafe(() -> {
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
                    ExecutionHelper.refreshWorkspace();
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
            ExecutionHelper.runSafe(() -> {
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
                                        org.eclipse.sirius.diagram.DDiagramElement de = null;
                                        if (!parentNode.getRepresentingParts().isEmpty()) {
                                            org.polarsys.capella.core.data.cs.Part parentPart = parentNode.getRepresentingParts().get(0);
                                            de = DiagramServices.createContainerNested(session, diagramName, parentPart, part, "PAB_Deployment");
                                            if (de == null) {
                                                de = DiagramServices.createContainerNested(session, diagramName, parentPart, part, "PAB_PC");
                                            }
                                        }
                                        if (de == null) {
                                            de = DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
                                        }

                                        result[0] = "SUCCESS: Created Behaviour Node PC '" + name + "' inside '"
                                                + parentNodeName
                                                + "' and added to diagram '" + diagramName + "'.";
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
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

                                    // Find or create the node PC's representative Part
                                    org.polarsys.capella.core.data.cs.Part nodePart = null;
                                    if (!nodePc.getRepresentingParts().isEmpty()) {
                                        nodePart = nodePc.getRepresentingParts().get(0);
                                    }
                                    if (nodePart == null) {
                                        nodePart = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE.createPart();
                                        nodePart.setName(nodePcName);
                                        nodePart.setAbstractType(nodePc);
                                        nodePc.getOwnedFeatures().add(nodePart);
                                    }

                                    // In Capella 6, deployment is modelled as a PartDeploymentLink
                                    org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink deployment = org.polarsys.capella.core.data.pa.deployment.DeploymentFactory.eINSTANCE
                                            .createPartDeploymentLink();

                                    // Set the element to be deployed and its location
                                    deployment.setDeployedElement(behaviorPart);
                                    deployment.setLocation(nodePart);

                                    // Add to Physical Architecture
                                    pa.getOwnedDeployments().add(deployment);

                                    result[0] = "SUCCESS: Deployed Behavior PC '" + behaviorPcName + "' onto Node PC '"
                                            + nodePcName + "'.";
                                }
                            });
                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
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

    public String createPhysicalFunction(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Create Physical Function") {
                                @Override
                                protected void doExecute() {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                            .findPhysicalArchitecture(project);
                                    if (pa != null) {
                                        org.polarsys.capella.core.data.pa.PhysicalFunction function = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE
                                                .createPhysicalFunction();
                                        function.setName(name);
                                        // Functions MUST be sub-functions of the Root Physical Function
                                        org.polarsys.capella.core.data.pa.PhysicalFunction rootPF = ModelHelper
                                                .getRootPhysicalFunction(pa);
                                        rootPF.getOwnedFunctions().add(function);
                                        result[0] = "SUCCESS: Created Physical Function '" + name + "'.";
                                    } else {
                                        result[0] = "ERROR: Physical Architecture not found.";
                                    }
                                }
                            });
                    session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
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

    public String allocatePhysicalFunction(final String functionName, final String componentName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    domain.getCommandStack().execute(
                            new org.eclipse.emf.transaction.RecordingCommand(domain, "Allocate Physical Function") {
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

                                    org.polarsys.capella.core.data.pa.PhysicalFunction pf = ModelHelper
                                            .findPhysicalFunctionByName(pa, functionName);
                                    org.polarsys.capella.core.data.pa.PhysicalComponent pc = ModelHelper
                                            .findPhysicalComponentByName(pa, componentName);

                                    if (pf == null) {
                                        result[0] = "ERROR: Physical Function '" + functionName + "' not found.";
                                        return;
                                    }
                                    if (pc == null) {
                                        result[0] = "ERROR: Physical Component '" + componentName + "' not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                            .createComponentFunctionalAllocation();
                                    alloc.setTargetElement(pf);
                                    alloc.setSourceElement(pc);
                                    pc.getOwnedFunctionalAllocation().add(alloc);

                                    result[0] = "SUCCESS: Allocated Physical Function '" + functionName
                                            + "' to Physical Component '" + componentName + "'.";
                                }
                            });
                    session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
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

    public String listPhysicalFunctions() {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                        .findPhysicalArchitecture(project);
                if (pa == null) {
                    result[0] = "ERROR: Physical Architecture not found.";
                    return;
                }

                StringBuilder sb = new StringBuilder("Physical Functions:\n");
                org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> it = pa.eAllContents();
                int count = 0;
                while (it.hasNext()) {
                    org.eclipse.emf.ecore.EObject obj = it.next();
                    if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalFunction) {
                        org.polarsys.capella.core.data.pa.PhysicalFunction pf = (org.polarsys.capella.core.data.pa.PhysicalFunction) obj;
                        sb.append("  - ").append(pf.getName());
                        // Show allocation info
                        if (!pf.getComponentFunctionalAllocations().isEmpty()) {
                            for (org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation a : pf
                                    .getComponentFunctionalAllocations()) {
                                if (a.getSourceElement() != null) {
                                    sb.append(" [allocated to: ");
                                    try {
                                        org.eclipse.emf.ecore.EStructuralFeature nameF = a.getSourceElement().eClass()
                                                .getEStructuralFeature("name");
                                        if (nameF != null)
                                            sb.append(a.getSourceElement().eGet(nameF));
                                    } catch (Exception e) {
                                        sb.append("unknown");
                                    }
                                    sb.append("]");
                                }
                            }
                        }
                        sb.append("\n");
                        count++;
                    }
                }
                sb.append("Total: ").append(count);
                result[0] = sb.toString();
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String listPhysicalComponents() {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                        .findPhysicalArchitecture(project);
                if (pa == null) {
                    result[0] = "ERROR: Physical Architecture not found.";
                    return;
                }

                StringBuilder sb = new StringBuilder("Physical Components:\n");
                org.eclipse.emf.common.util.TreeIterator<org.eclipse.emf.ecore.EObject> it = pa.eAllContents();
                int count = 0;
                while (it.hasNext()) {
                    org.eclipse.emf.ecore.EObject obj = it.next();
                    if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                        org.polarsys.capella.core.data.pa.PhysicalComponent pc = (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
                        String nature = (pc.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE)
                                ? "NODE"
                                : "BEHAVIOR";
                        sb.append("  - [").append(nature).append("] ").append(pc.getName());
                        // Show parent if nested
                        if (pc.eContainer() instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                            sb.append(" (inside: ")
                                    .append(((org.polarsys.capella.core.data.pa.PhysicalComponent) pc.eContainer())
                                            .getName())
                                    .append(")");
                        }
                        sb.append("\n");
                        count++;
                    }
                }
                sb.append("Total: ").append(count);
                result[0] = sb.toString();
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }
}
