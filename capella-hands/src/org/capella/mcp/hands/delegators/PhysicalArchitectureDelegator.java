package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.*;

import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.ui.PlatformUI;

public class PhysicalArchitectureDelegator {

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
                                        DiagramServices.createContainer(session, diagramName, part, "PAB_PC");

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
}
