package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.*;

import org.eclipse.core.runtime.NullProgressMonitor;

public class SystemEngineeringDelegator {

    public String createSystemActor(final String name) {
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

    public String createSystemComponent(final String name) {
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
            ExecutionHelper.runSafe(() -> {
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
                    ExecutionHelper.refreshWorkspace();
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
            ExecutionHelper.runSafe(() -> {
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
                    ExecutionHelper.refreshWorkspace();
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
}
