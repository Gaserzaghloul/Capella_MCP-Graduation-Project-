package org.capella.mcp.hands.utils;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;

/**
 * Helper class for navigating and searching the Capella model structure.
 */
public class ModelHelper {

    /**
     * Finds the Capella Project root in the session resources.
     */
    public static org.polarsys.capella.core.data.capellamodeller.Project findProject(
            org.eclipse.sirius.business.api.session.Session session) {
        for (Resource resource : session.getSemanticResources()) {
            for (EObject content : resource.getContents()) {
                if (content instanceof org.polarsys.capella.core.data.capellamodeller.Project) {
                    return (org.polarsys.capella.core.data.capellamodeller.Project) content;
                }
            }
        }
        return null;
    }

    /**
     * Finds the System Analysis root in the project.
     */
    public static org.polarsys.capella.core.data.ctx.SystemAnalysis findSystemAnalysis(
            org.polarsys.capella.core.data.capellamodeller.Project project) {
        for (org.polarsys.capella.core.data.capellamodeller.ModelRoot model : project.getOwnedModelRoots()) {
            if (model instanceof org.polarsys.capella.core.data.capellamodeller.SystemEngineering) {
                for (org.polarsys.capella.core.data.capellacore.ModellingArchitecture arch : ((org.polarsys.capella.core.data.capellamodeller.SystemEngineering) model)
                        .getOwnedArchitectures()) {
                    if (arch instanceof org.polarsys.capella.core.data.ctx.SystemAnalysis) {
                        return (org.polarsys.capella.core.data.ctx.SystemAnalysis) arch;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Finds the Logical Architecture root in the project.
     */
    public static org.polarsys.capella.core.data.la.LogicalArchitecture findLogicalArchitecture(
            org.polarsys.capella.core.data.capellamodeller.Project project) {
        for (org.polarsys.capella.core.data.capellamodeller.ModelRoot model : project.getOwnedModelRoots()) {
            if (model instanceof org.polarsys.capella.core.data.capellamodeller.SystemEngineering) {
                for (org.polarsys.capella.core.data.capellacore.ModellingArchitecture arch : ((org.polarsys.capella.core.data.capellamodeller.SystemEngineering) model)
                        .getOwnedArchitectures()) {
                    if (arch instanceof org.polarsys.capella.core.data.la.LogicalArchitecture) {
                        return (org.polarsys.capella.core.data.la.LogicalArchitecture) arch;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Finds the Physical Architecture root in the project.
     */
    public static org.polarsys.capella.core.data.pa.PhysicalArchitecture findPhysicalArchitecture(
            org.polarsys.capella.core.data.capellamodeller.Project project) {
        for (org.polarsys.capella.core.data.capellamodeller.ModelRoot model : project.getOwnedModelRoots()) {
            if (model instanceof org.polarsys.capella.core.data.capellamodeller.SystemEngineering) {
                for (org.polarsys.capella.core.data.capellacore.ModellingArchitecture arch : ((org.polarsys.capella.core.data.capellamodeller.SystemEngineering) model)
                        .getOwnedArchitectures()) {
                    if (arch instanceof org.polarsys.capella.core.data.pa.PhysicalArchitecture) {
                        return (org.polarsys.capella.core.data.pa.PhysicalArchitecture) arch;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Gets or creates the System Component Package.
     */
    public static org.polarsys.capella.core.data.ctx.SystemComponentPkg getOrCreateSystemComponentPkg(
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa) {
        org.polarsys.capella.core.data.ctx.SystemComponentPkg pkg = sa.getOwnedSystemComponentPkg();
        if (pkg == null) {
            pkg = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE.createSystemComponentPkg();
            pkg.setName("Structure");
            sa.setOwnedSystemComponentPkg(pkg);
        }
        return pkg;
    }

    public static org.polarsys.capella.core.data.ctx.SystemComponentPkg getOrCreateSystemActorPkg(
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa) {
        org.polarsys.capella.core.data.ctx.SystemComponentPkg structurePkg = getOrCreateSystemComponentPkg(sa);
        for (org.polarsys.capella.core.data.ctx.SystemComponentPkg sub : structurePkg.getOwnedSystemComponentPkgs()) {
            if ("Actors".equals(sub.getName())) {
                return sub;
            }
        }
        org.polarsys.capella.core.data.ctx.SystemComponentPkg actorPkg = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                .createSystemComponentPkg();
        actorPkg.setName("Actors");
        structurePkg.getOwnedSystemComponentPkgs().add(actorPkg);
        return actorPkg;
    }

    /**
     * Gets or creates the System Function Package.
     */
    public static org.polarsys.capella.core.data.ctx.SystemFunctionPkg getOrCreateSystemFunctionPkg(
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa) {
        org.polarsys.capella.core.data.ctx.SystemFunctionPkg pkg = (org.polarsys.capella.core.data.ctx.SystemFunctionPkg) sa
                .getOwnedFunctionPkg();
        if (pkg == null) {
            pkg = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE.createSystemFunctionPkg();
            pkg.setName("System Functions");
            sa.setOwnedFunctionPkg(pkg);
        }
        return pkg;
    }

    /**
     * Gets (or creates) the Root System Function.
     *
     * In Capella, ALL user-defined system functions must be owned sub-functions of
     * the Root System Function, not direct children of SystemFunctionPkg.
     * The transition engine only traverses getOwnedFunctions() of the root.
     */
    public static org.polarsys.capella.core.data.ctx.SystemFunction getRootSystemFunction(
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa) {
        org.polarsys.capella.core.data.ctx.SystemFunctionPkg pkg = getOrCreateSystemFunctionPkg(sa);
        // The root system function is the first (and normally only) SystemFunction
        // directly owned by the pkg.
        if (!pkg.getOwnedSystemFunctions().isEmpty()) {
            return pkg.getOwnedSystemFunctions().get(0);
        }
        // Create it if it doesn't exist yet (e.g. freshly created project)
        org.polarsys.capella.core.data.ctx.SystemFunction root = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                .createSystemFunction();
        root.setName("Root System Function");
        pkg.getOwnedSystemFunctions().add(root);
        return root;
    }

    /**
     * Gets or creates the Logical Component Package.
     */
    public static org.polarsys.capella.core.data.la.LogicalComponentPkg getOrCreateLogicalPkg(
            org.polarsys.capella.core.data.la.LogicalArchitecture la) {
        org.polarsys.capella.core.data.la.LogicalComponentPkg pkg = la.getOwnedLogicalComponentPkg();
        if (pkg == null) {
            pkg = org.polarsys.capella.core.data.la.LaFactory.eINSTANCE.createLogicalComponentPkg();
            pkg.setName("Logical Components");
            la.setOwnedLogicalComponentPkg(pkg);
        }
        return pkg;
    }

    /**
     * Gets or creates the Physical Component Package.
     */
    public static org.polarsys.capella.core.data.pa.PhysicalComponentPkg getOrCreatePhysicalPkg(
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa) {
        org.polarsys.capella.core.data.pa.PhysicalComponentPkg pkg = pa.getOwnedPhysicalComponentPkg();
        if (pkg == null) {
            pkg = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalComponentPkg();
            pkg.setName("Physical Components");
            pa.setOwnedPhysicalComponentPkg(pkg);
        }
        return pkg;
    }

    /**
     * Finds a System Component by its exact name within the System Analysis.
     */
    public static org.polarsys.capella.core.data.ctx.SystemComponent findSystemComponentByName(
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa, String name) {
        if (sa == null || name == null)
            return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = sa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.ctx.SystemComponent) {
                org.polarsys.capella.core.data.ctx.SystemComponent sc = (org.polarsys.capella.core.data.ctx.SystemComponent) obj;
                if (name.equals(sc.getName())) {
                    return sc;
                }
            }
        }
        return null;
    }

    /**
     * Finds a System Function by its exact name within the System Analysis.
     */
    public static org.polarsys.capella.core.data.ctx.SystemFunction findSystemFunctionByName(
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa, String name) {
        if (sa == null || name == null)
            return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = sa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.ctx.SystemFunction) {
                org.polarsys.capella.core.data.ctx.SystemFunction sf = (org.polarsys.capella.core.data.ctx.SystemFunction) obj;
                if (name.equals(sf.getName())) {
                    return sf;
                }
            }
        }
        return null;
    }

    /**
     * Finds a Physical Component by its exact name within the Physical
     * Architecture.
     */
    public static org.polarsys.capella.core.data.pa.PhysicalComponent findPhysicalComponentByName(
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa, String name) {
        if (pa == null || name == null)
            return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                org.polarsys.capella.core.data.pa.PhysicalComponent pc = (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
                if (name.equals(pc.getName())) {
                    return pc;
                }
            }
        }
        return null;
    }

    /**
     * Finds a Logical Component by its exact name within the Logical Architecture.
     */
    public static org.polarsys.capella.core.data.la.LogicalComponent findLogicalComponentByName(
            org.polarsys.capella.core.data.la.LogicalArchitecture la, String name) {
        if (la == null || name == null)
            return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = la.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.la.LogicalComponent) {
                org.polarsys.capella.core.data.la.LogicalComponent lc = (org.polarsys.capella.core.data.la.LogicalComponent) obj;
                if (name.equals(lc.getName())) {
                    return lc;
                }
            }
        }
        return null;
    }

    /**
     * Finds a Logical Function by its exact name within the Logical Architecture.
     */
    public static org.polarsys.capella.core.data.la.LogicalFunction findLogicalFunctionByName(
            org.polarsys.capella.core.data.la.LogicalArchitecture la, String name) {
        if (la == null || name == null)
            return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = la.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.la.LogicalFunction) {
                org.polarsys.capella.core.data.la.LogicalFunction lf = (org.polarsys.capella.core.data.la.LogicalFunction) obj;
                if (name.equals(lf.getName())) {
                    return lf;
                }
            }
        }
        return null;
    }

    /**
     * Searches both System Analysis and Logical Architecture for an AbstractFunction
     * by name. Returns the first match found.
     */
    public static org.polarsys.capella.core.data.fa.AbstractFunction findAbstractFunctionInProject(
            org.polarsys.capella.core.data.capellamodeller.Project project, String name) {
        if (project == null || name == null)
            return null;

        // Search SA
        org.polarsys.capella.core.data.ctx.SystemAnalysis sa = findSystemAnalysis(project);
        if (sa != null) {
            org.eclipse.emf.common.util.TreeIterator<EObject> it = sa.eAllContents();
            while (it.hasNext()) {
                EObject obj = it.next();
                if (obj instanceof org.polarsys.capella.core.data.fa.AbstractFunction) {
                    org.polarsys.capella.core.data.fa.AbstractFunction f =
                            (org.polarsys.capella.core.data.fa.AbstractFunction) obj;
                    if (name.equals(f.getName()))
                        return f;
                }
            }
        }

        // Search LA
        org.polarsys.capella.core.data.la.LogicalArchitecture la = findLogicalArchitecture(project);
        if (la != null) {
            org.eclipse.emf.common.util.TreeIterator<EObject> it = la.eAllContents();
            while (it.hasNext()) {
                EObject obj = it.next();
                if (obj instanceof org.polarsys.capella.core.data.fa.AbstractFunction) {
                    org.polarsys.capella.core.data.fa.AbstractFunction f =
                            (org.polarsys.capella.core.data.fa.AbstractFunction) obj;
                    if (name.equals(f.getName()))
                        return f;
                }
            }
        }

        // Search PA
        org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = findPhysicalArchitecture(project);
        if (pa != null) {
            org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
            while (it.hasNext()) {
                EObject obj = it.next();
                if (obj instanceof org.polarsys.capella.core.data.fa.AbstractFunction) {
                    org.polarsys.capella.core.data.fa.AbstractFunction f =
                            (org.polarsys.capella.core.data.fa.AbstractFunction) obj;
                    if (name.equals(f.getName()))
                        return f;
                }
            }
        }
        return null;
    }

    /**
     * Gets or creates a FunctionOutputPort on the given function.
     * Uses AbstractFunction.getOutputs() which is the Capella 6 API.
     */
    public static org.polarsys.capella.core.data.fa.FunctionOutputPort getOrCreateFunctionOutputPort(
            org.polarsys.capella.core.data.fa.AbstractFunction fn, String portName) {
        // getOutputs() returns the list of FunctionOutputPort owned by this function
        for (Object obj : fn.getOutputs()) {
            if (obj instanceof org.polarsys.capella.core.data.fa.FunctionOutputPort) {
                return (org.polarsys.capella.core.data.fa.FunctionOutputPort) obj;
            }
        }
        org.polarsys.capella.core.data.fa.FunctionOutputPort fop =
                org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE.createFunctionOutputPort();
        fop.setName(portName);
        fn.getOutputs().add(fop);
        return fop;
    }

    /**
     * Gets or creates a FunctionInputPort on the given function.
     * Uses AbstractFunction.getInputs() which is the Capella 6 API.
     */
    public static org.polarsys.capella.core.data.fa.FunctionInputPort getOrCreateFunctionInputPort(
            org.polarsys.capella.core.data.fa.AbstractFunction fn, String portName) {
        // getInputs() returns the list of FunctionInputPort owned by this function
        for (Object obj : fn.getInputs()) {
            if (obj instanceof org.polarsys.capella.core.data.fa.FunctionInputPort) {
                return (org.polarsys.capella.core.data.fa.FunctionInputPort) obj;
            }
        }
        org.polarsys.capella.core.data.fa.FunctionInputPort fip =
                org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE.createFunctionInputPort();
        fip.setName(portName);
        fn.getInputs().add(fip);
        return fip;
    }

    /**
     * Gets or creates a ComponentPort (kind=FLOW) on the given component.
     * ComponentPort lives in the fa package; components expose it via getContainedComponentPorts().
     * NOTE: kind is set but orientation (CommunicationLinkKind) is intentionally dropped
     * because it is not a direct attribute on ComponentPort in Capella 6.
     */
    public static org.polarsys.capella.core.data.fa.ComponentPort getOrCreateComponentPort(
            org.polarsys.capella.core.data.cs.Component component, String portName,
            org.polarsys.capella.core.data.fa.ComponentPortKind kind) {
        // getContainedComponentPorts() returns EList<ComponentPort> -- correct in Capella 6
        for (org.polarsys.capella.core.data.fa.ComponentPort p : component.getContainedComponentPorts()) {
            if (portName.equals(p.getName()))
                return p;
        }
        org.polarsys.capella.core.data.fa.ComponentPort port =
                org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE.createComponentPort();
        port.setName(portName);
        port.setKind(kind);
        component.getContainedComponentPorts().add(port);
        return port;
    }

    /**
     * Finds a PhysicalComponent (NODE nature) by name within the Physical Architecture.
     */
    public static org.polarsys.capella.core.data.pa.PhysicalComponent findNodePhysicalComponentByName(
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa, String name) {
        if (pa == null || name == null) return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                org.polarsys.capella.core.data.pa.PhysicalComponent pc =
                        (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
                if (name.equals(pc.getName())
                        && pc.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE)
                    return pc;
            }
        }
        return null;
    }

    /**
     * Finds a PhysicalComponent (BEHAVIOR nature) by name within the Physical Architecture.
     */
    public static org.polarsys.capella.core.data.pa.PhysicalComponent findBehaviorPhysicalComponentByName(
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa, String name) {
        if (pa == null || name == null) return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                org.polarsys.capella.core.data.pa.PhysicalComponent pc =
                        (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
                if (name.equals(pc.getName())
                        && pc.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR)
                    return pc;
            }
        }
        return null;
    }

    /**
     * Finds a Physical Function by its exact name within the Physical Architecture.
     */
    public static org.polarsys.capella.core.data.pa.PhysicalFunction findPhysicalFunctionByName(
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa, String name) {
        if (pa == null || name == null)
            return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (obj instanceof org.polarsys.capella.core.data.pa.PhysicalFunction) {
                org.polarsys.capella.core.data.pa.PhysicalFunction pf =
                        (org.polarsys.capella.core.data.pa.PhysicalFunction) obj;
                if (name.equals(pf.getName()))
                    return pf;
            }
        }
        return null;
    }

    /**
     * Gets (or creates) the Root Physical Function.
     * All user-defined physical functions must be sub-functions of the Root Physical Function.
     */
    public static org.polarsys.capella.core.data.pa.PhysicalFunction getRootPhysicalFunction(
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa) {
        org.polarsys.capella.core.data.pa.PhysicalFunctionPkg pkg =
                (org.polarsys.capella.core.data.pa.PhysicalFunctionPkg) pa.getOwnedFunctionPkg();
        if (pkg == null) {
            pkg = org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalFunctionPkg();
            pkg.setName("Physical Functions");
            pa.setOwnedFunctionPkg(pkg);
        }
        if (!pkg.getOwnedPhysicalFunctions().isEmpty()) {
            return pkg.getOwnedPhysicalFunctions().get(0);
        }
        org.polarsys.capella.core.data.pa.PhysicalFunction root =
                org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalFunction();
        root.setName("Root Physical Function");
        pkg.getOwnedPhysicalFunctions().add(root);
        return root;
    }
}
