package org.capella.mcp.hands;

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
}
