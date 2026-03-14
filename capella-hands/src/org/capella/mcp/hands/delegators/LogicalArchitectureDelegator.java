package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.*;

import org.eclipse.core.runtime.NullProgressMonitor;

public class LogicalArchitectureDelegator {

    public String createLogicalComponent(final String name) {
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

    public String allocateLogicalFunctionToLogicalComponent(final String functionName, final String componentName) {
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
}
