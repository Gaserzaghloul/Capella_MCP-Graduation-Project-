package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.*;

import org.eclipse.ui.PlatformUI;
import org.eclipse.core.runtime.NullProgressMonitor;

public class TransitionDelegator {

    public String transitionSystemFunctionToLogical(final String systemFunctionName) {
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
                    if (!ExecutionHelper.isDeferSave()) session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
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
            ExecutionHelper.runSafe(() -> {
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
                    if (!ExecutionHelper.isDeferSave()) session.save(new org.eclipse.core.runtime.NullProgressMonitor());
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

    public String transitionLogicalActorToPhysical(final String actorName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.la.LogicalArchitecture la = ModelHelper.findLogicalArchitecture(project);
                    if (la == null) {
                        result[0] = "ERROR: Logical Architecture layer not found.";
                        return;
                    }

                    org.polarsys.capella.core.data.la.LogicalComponent actor = ModelHelper.findLogicalComponentByName(la,
                            actorName);
                    if (actor == null || !actor.isActor()) {
                        result[0] = "ERROR: Logical Actor '" + actorName + "' not found.";
                        return;
                    }

                    org.polarsys.capella.common.ef.command.ICommand transitionCmd = org.polarsys.capella.core.transition.system.topdown.commands.TransitionCommandHelper
                            .getInstance().getActorTransitionCommand(
                                    java.util.Collections.singletonList(actor),
                                    new org.eclipse.core.runtime.NullProgressMonitor());

                    if (transitionCmd == null) {
                        result[0] = "ERROR: Actor transition command was null.";
                        return;
                    }

                    org.polarsys.capella.common.ef.ExecutionManager em = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance()
                            .getExecutionManager(session.getTransactionalEditingDomain());
                    em.execute(transitionCmd);
                    if (!ExecutionHelper.isDeferSave()) session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                    result[0] = "SUCCESS: Transitioned Logical Actor '" + actorName + "' to Physical Architecture.";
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

                        if (!ExecutionHelper.isDeferSave()) session.save(monitor);
                        ExecutionHelper.refreshWorkspace();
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
                        if (!ExecutionHelper.isDeferSave()) session.save(monitor);
                        ExecutionHelper.refreshWorkspace();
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
}
