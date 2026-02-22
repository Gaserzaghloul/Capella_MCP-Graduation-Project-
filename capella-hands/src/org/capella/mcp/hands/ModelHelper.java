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
}
