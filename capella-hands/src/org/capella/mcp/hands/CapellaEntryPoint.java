package org.capella.mcp.hands;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.ui.PlatformUI;

/**
 * Entry point exposed to Python via Py4J.
 * Delegates work to specialized helper classes.
 */
public class CapellaEntryPoint {

    public String ping() {
        return "Pong from modular Capella Hands! \ud83c\udfaf";
    }

    public String createLogicalComponent(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                    .getInstance()
                    .getExecutionManager(session.getTransactionalEditingDomain());
            em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                @Override
                public void run() {
                    try {
                        org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                .findProject(session);
                        org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper
                                .findLogicalArchitecture(project);
                        if (la != null) {
                            org.polarsys.capella.core.data.la.LogicalComponent component = org.polarsys.capella.core.data.la.LaFactory.eINSTANCE
                                    .createLogicalComponent();
                            component.setName(name);
                            ModelHelper.getOrCreateLogicalPkg(la).getOwnedLogicalComponents().add(component);
                            session.save(new NullProgressMonitor());
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                @Override
                public boolean isReadOnly() {
                    return false;
                }
            });
            return "SUCCESS: Created Logical Component '" + name + "'.";
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String createPhysicalComponent(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                    .getInstance()
                    .getExecutionManager(session.getTransactionalEditingDomain());
            em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                @Override
                public void run() {
                    try {
                        org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                .findProject(session);
                        org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                .findPhysicalArchitecture(project);
                        if (pa != null) {
                            org.polarsys.capella.core.data.pa.PhysicalComponent component = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE
                                    .createPhysicalComponent();
                            component.setName(name);
                            component.setNature(org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR);
                            ModelHelper.getOrCreatePhysicalPkg(pa).getOwnedPhysicalComponents().add(component);
                            session.save(new NullProgressMonitor());
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                @Override
                public boolean isReadOnly() {
                    return false;
                }
            });
            return "SUCCESS: Created Physical Component '" + name + "'.";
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
            } catch (Exception e) {
                result[0] = "ERROR: " + e.getMessage();
            }
        });
        return result[0];
    }

    public String createLogicalArchitectureBlank(String diagramName) {
        return createDiagram(diagramName, "Logical Architecture", "Logical Architecture Blank");
    }

    public String createNodePC(final String diagramName, final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                    .getInstance()
                    .getExecutionManager(session.getTransactionalEditingDomain());
            em.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                @Override
                public void run() {
                    try {
                        org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                .findProject(session);
                        org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper
                                .findPhysicalArchitecture(project);
                        if (pa != null) {
                            // 1. Create Semantic Element
                            org.polarsys.capella.core.data.pa.PhysicalComponent component = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE
                                    .createPhysicalComponent();
                            component.setName(name);
                            component.setNature(org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE);

                            // Add to model
                            org.polarsys.capella.core.data.pa.PhysicalComponentPkg pkg = ModelHelper
                                    .getOrCreatePhysicalPkg(pa);
                            pkg.getOwnedPhysicalComponents().add(component);

                            // 2. Create Part (Capella requires Parts for components)
                            // Note: getOrCreatePhysicalPkg might return a pkg, but we usually add to the
                            // root pkg or a sub-pkg.
                            // Standard Capella creates a Part for the Component as well.
                            // The tool 'node.pc' in odesign creates a Part.

                            // Actually, standard Capella behavior: when you create a PC, if it's in a Pkg,
                            // it might not strictly NEED a Part if it's just a type, but on a PAB
                            // (Architecture Blank), we usually visualize the PART (Property) or the
                            // Component itself if it's a "Node"?
                            // Looking at 'node.pc' tool in odesign line 2603: creates instance 'cs.Part'.

                            // Let's create the Part.
                            org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                    .createPart();
                            part.setAbstractType(component);
                            part.setName(name); // Part name usually matches component name initially
                            pkg.getOwnedParts().add(part);

                            // 3. Create View on Diagram
                            // We visualize the Part, not the Component, on PAB usually.
                            // ODesign line 2431: containerMappings name="PAB_PC" domainClass="cs.Part".
                            // So we must pass the PART to the DiagramServices.

                            DiagramServices.createContainer(session, diagramName, part, "PAB_PC");

                            session.save(new NullProgressMonitor());
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                @Override
                public boolean isReadOnly() {
                    return false;
                }
            });
            return "SUCCESS: Created Node PC '" + name + "' on diagram '" + diagramName + "'.";
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String createPhysicalArchitectureBlank(String diagramName) {
        return createDiagram(diagramName, "Physical Architecture", "Physical Architecture Blank");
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
}
