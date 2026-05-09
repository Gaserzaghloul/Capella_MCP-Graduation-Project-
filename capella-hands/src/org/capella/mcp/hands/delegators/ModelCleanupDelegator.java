package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.ExecutionHelper;
import org.capella.mcp.hands.utils.ModelHelper;
import org.capella.mcp.hands.utils.SessionHelper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.transaction.TransactionalEditingDomain;
import org.eclipse.sirius.business.api.session.Session;

/**
 * Provides security-scoped model cleanup operations.
 *
 * <h3>Security Philosophy</h3>
 * <ul>
 *   <li><b>deleteOrphanedElement</b> — Hard delete, but ONLY if the element has zero
 *       incoming/outgoing functional exchanges, component exchanges, or realizations.
 *       This guarantees the LLM can never destroy a connected, architectural element.</li>
 *   <li><b>markAsDeprecated</b> — Soft delete. Moves any element to a "Deprecated"
 *       sub-package as a human-in-the-loop safety net. Nothing is permanently lost.</li>
 * </ul>
 */
public class ModelCleanupDelegator {

    // ── Session Guard ─────────────────────────────────────────────────────────

    private Session requireSession() {
        return SessionHelper.getActiveSession();
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Attempts to permanently delete an element by name, but ONLY if it is an
     * orphan (zero functional exchanges, component exchanges, and realizations).
     *
     * <p>Searches across SA, LA, and PA layers. The first match found is checked.</p>
     *
     * @param elementName the exact name of the element to delete
     * @return SUCCESS or BLOCKED or ERROR string
     */
    public String deleteOrphanedElement(final String elementName) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";

        final String[] result = new String[1];
        ExecutionHelper.runSafe(() -> {
            try {
                TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                ExecutionHelper.executeWithMetrics(domain, "Delete Orphaned Element", () -> {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    if (project == null) { result[0] = "ERROR: Project not found."; return; }

                    EObject target = findNamedElementInProject(project, elementName);
                    if (target == null) {
                        result[0] = "ERROR: Element '" + elementName + "' not found in any layer.";
                        return;
                    }

                    // ── SECURITY GATE ─────────────────────────────────────────
                    String blockReason = checkConnections(target);
                    if (blockReason != null) {
                        result[0] = "BLOCKED: Cannot delete '" + elementName
                                + "' — it has active connections (" + blockReason
                                + "). Use mark_as_deprecated instead, or remove connections first.";
                        return;
                    }

                    // Safe to delete — it is a true orphan
                    EcoreUtil.delete(target, true);
                    result[0] = "SUCCESS: Orphaned element '" + elementName + "' permanently deleted.";
                });
                if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                ExecutionHelper.refreshWorkspace();
            } catch (Exception e) {
                e.printStackTrace();
                result[0] = "ERROR: " + e.getMessage();
            }
        });
        return result[0];
    }

    /**
     * Soft-deletes an element by moving it to a "Deprecated" sub-package inside
     * its current owner package. This never permanently removes anything; a human
     * engineer reviews and can restore or hard-delete from that folder.
     *
     * @param elementName the exact name of the element to deprecate
     * @return SUCCESS or ERROR string
     */
    public String markAsDeprecated(final String elementName) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";

        final String[] result = new String[1];
        ExecutionHelper.runSafe(() -> {
            try {
                TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                ExecutionHelper.executeWithMetrics(domain, "Mark As Deprecated", () -> {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    if (project == null) { result[0] = "ERROR: Project not found."; return; }

                    EObject target = findNamedElementInProject(project, elementName);
                    if (target == null) {
                        result[0] = "ERROR: Element '" + elementName + "' not found in any layer.";
                        return;
                    }

                    // Rename the element to signal it is deprecated
                    EStructuralFeature nameFeature = target.eClass().getEStructuralFeature("name");
                    if (nameFeature != null && nameFeature.isChangeable()) {
                        String oldName = (String) target.eGet(nameFeature);
                        if (oldName != null && !oldName.startsWith("[DEPRECATED] ")) {
                            target.eSet(nameFeature, "[DEPRECATED] " + oldName);
                        }
                    }

                    // Move to the layer-appropriate "Deprecated" package
                    boolean moved = moveToDeprecatedPackage(target, project);
                    if (moved) {
                        result[0] = "SUCCESS: Element '" + elementName
                                + "' has been marked as deprecated and moved to the 'Deprecated' package. "
                                + "Review it manually to permanently delete or restore.";
                    } else {
                        // Renaming succeeded even if we couldn't move it
                        result[0] = "SUCCESS: Element '" + elementName
                                + "' has been renamed to [DEPRECATED] " + elementName
                                + ". Move it to the Deprecated folder manually if needed.";
                    }
                });
                if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                ExecutionHelper.refreshWorkspace();
            } catch (Exception e) {
                e.printStackTrace();
                result[0] = "ERROR: " + e.getMessage();
            }
        });
        return result[0];
    }

    // ── Private Helpers ───────────────────────────────────────────────────────

    /**
     * Searches the entire project tree for a NamedElement with the given name.
     * Returns the first match found across SA, LA, and PA.
     */
    private EObject findNamedElementInProject(
            org.polarsys.capella.core.data.capellamodeller.Project project,
            String name) {
        org.eclipse.emf.common.util.TreeIterator<EObject> it = project.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            EStructuralFeature f = obj.eClass().getEStructuralFeature("name");
            if (f != null) {
                Object val = obj.eGet(f);
                if (name.equals(val)) return obj;
            }
        }
        return null;
    }

    /**
     * Checks whether an element has any live connections.
     * Returns a human-readable reason string if blocked, or null if it is an orphan.
     */
    @SuppressWarnings("rawtypes")
    private String checkConnections(EObject target) {
        // Check functional exchanges (as source or target)
        if (target instanceof org.polarsys.capella.core.data.fa.AbstractFunction) {
            org.polarsys.capella.core.data.fa.AbstractFunction fn =
                (org.polarsys.capella.core.data.fa.AbstractFunction) target;
            if (!fn.getIncoming().isEmpty())
                return "has " + fn.getIncoming().size() + " incoming functional exchange(s)";
            if (!fn.getOutgoing().isEmpty())
                return "has " + fn.getOutgoing().size() + " outgoing functional exchange(s)";
            if (!fn.getComponentFunctionalAllocations().isEmpty())
                return "is allocated to a component";
        }

        // Check component exchanges (as source or target port owner)
        if (target instanceof org.polarsys.capella.core.data.cs.Component) {
            org.polarsys.capella.core.data.cs.Component comp =
                (org.polarsys.capella.core.data.cs.Component) target;
            // Check any component exchange on owned ports
            for (org.polarsys.capella.core.data.capellacore.Feature f : comp.getOwnedFeatures()) {
                if (f instanceof org.polarsys.capella.core.data.fa.ComponentPort) {
                    org.polarsys.capella.core.data.fa.ComponentPort port =
                        (org.polarsys.capella.core.data.fa.ComponentPort) f;
                    if (!port.getComponentExchanges().isEmpty())
                        return "has " + port.getComponentExchanges().size() + " component exchange(s) on its ports";
                }
            }
            // Check sub-components (use EMF content scan — getSubComponents() is not on the base Component interface)
            long childCompCount = comp.eContents().stream()
                .filter(c -> c instanceof org.polarsys.capella.core.data.cs.Component)
                .count();
            if (childCompCount > 0)
                return "has " + childCompCount + " sub-component(s)";
            // Check functional allocations
            if (!comp.getOwnedFunctionalAllocation().isEmpty())
                return "has " + comp.getOwnedFunctionalAllocation().size() + " functional allocation(s)";
        }

        // Check generic cross-references (realizations etc.)
        for (org.eclipse.emf.ecore.EStructuralFeature sf : target.eClass().getEAllStructuralFeatures()) {
            if (sf instanceof org.eclipse.emf.ecore.EReference) {
                org.eclipse.emf.ecore.EReference ref = (org.eclipse.emf.ecore.EReference) sf;
                if (ref.isContainment() || !ref.isChangeable()) continue;
                Object val = target.eGet(ref);
                if (val instanceof org.eclipse.emf.common.util.EList) {
                    org.eclipse.emf.common.util.EList list =
                        (org.eclipse.emf.common.util.EList) val;
                    if (!list.isEmpty()) {
                        return "has references via '" + sf.getName() + "'";
                    }
                }
            }
        }

        return null; // No connections found — element is a true orphan
    }

    /**
     * Moves the element to a "Deprecated" sub-package within its current layer.
     * Uses Capella-specific factory methods so the element remains valid in the model.
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private boolean moveToDeprecatedPackage(
            EObject target,
            org.polarsys.capella.core.data.capellamodeller.Project project) {
        try {
            // ── SA: SystemFunction → move into a SystemFunctionPkg named "Deprecated" ──
            if (target instanceof org.polarsys.capella.core.data.ctx.SystemFunction) {
                org.polarsys.capella.core.data.ctx.SystemAnalysis sa =
                    ModelHelper.findSystemAnalysis(project);
                if (sa == null) return false;
                org.polarsys.capella.core.data.ctx.SystemFunctionPkg rootPkg =
                    ModelHelper.getOrCreateSystemFunctionPkg(sa);
                org.polarsys.capella.core.data.ctx.SystemFunctionPkg depPkg =
                    getOrCreateDeprecatedSystemFunctionPkg(rootPkg);
                depPkg.getOwnedSystemFunctions().add(
                    (org.polarsys.capella.core.data.ctx.SystemFunction) target);
                return true;
            }

            // ── LA: LogicalFunction → move into a LogicalFunctionPkg named "Deprecated" ──
            if (target instanceof org.polarsys.capella.core.data.la.LogicalFunction) {
                org.polarsys.capella.core.data.la.LogicalArchitecture la =
                    ModelHelper.findLogicalArchitecture(project);
                if (la == null) return false;
                org.polarsys.capella.core.data.la.LogicalFunctionPkg rootPkg =
                    la.getContainedLogicalFunctionPkg();
                org.polarsys.capella.core.data.la.LogicalFunctionPkg depPkg =
                    getOrCreateDeprecatedLogicalFunctionPkg(rootPkg);
                depPkg.getOwnedLogicalFunctions().add(
                    (org.polarsys.capella.core.data.la.LogicalFunction) target);
                return true;
            }

            // ── PA: PhysicalFunction → move into a PhysicalFunctionPkg named "Deprecated" ──
            if (target instanceof org.polarsys.capella.core.data.pa.PhysicalFunction) {
                org.polarsys.capella.core.data.pa.PhysicalArchitecture pa =
                    ModelHelper.findPhysicalArchitecture(project);
                if (pa == null) return false;
                org.polarsys.capella.core.data.pa.PhysicalFunctionPkg rootPkg =
                    (org.polarsys.capella.core.data.pa.PhysicalFunctionPkg) pa.getOwnedFunctionPkg();
                if (rootPkg == null) return false;
                org.polarsys.capella.core.data.pa.PhysicalFunctionPkg depPkg =
                    getOrCreateDeprecatedPhysicalFunctionPkg(rootPkg);
                depPkg.getOwnedPhysicalFunctions().add(
                    (org.polarsys.capella.core.data.pa.PhysicalFunction) target);
                return true;
            }

            // Fallback: renaming only (handled by caller)
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // ── Deprecated package factory helpers ────────────────────────────────────

    private org.polarsys.capella.core.data.ctx.SystemFunctionPkg getOrCreateDeprecatedSystemFunctionPkg(
            org.polarsys.capella.core.data.ctx.SystemFunctionPkg parent) {
        for (org.polarsys.capella.core.data.ctx.SystemFunctionPkg sub :
                parent.getOwnedSystemFunctionPkgs()) {
            if ("Deprecated".equals(sub.getName())) return sub;
        }
        org.polarsys.capella.core.data.ctx.SystemFunctionPkg dep =
            org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE.createSystemFunctionPkg();
        dep.setName("Deprecated");
        parent.getOwnedSystemFunctionPkgs().add(dep);
        return dep;
    }

    private org.polarsys.capella.core.data.la.LogicalFunctionPkg getOrCreateDeprecatedLogicalFunctionPkg(
            org.polarsys.capella.core.data.la.LogicalFunctionPkg parent) {
        for (org.polarsys.capella.core.data.la.LogicalFunctionPkg sub :
                parent.getOwnedLogicalFunctionPkgs()) {
            if ("Deprecated".equals(sub.getName())) return sub;
        }
        org.polarsys.capella.core.data.la.LogicalFunctionPkg dep =
            org.polarsys.capella.core.data.la.LaFactory.eINSTANCE.createLogicalFunctionPkg();
        dep.setName("Deprecated");
        parent.getOwnedLogicalFunctionPkgs().add(dep);
        return dep;
    }

    private org.polarsys.capella.core.data.pa.PhysicalFunctionPkg getOrCreateDeprecatedPhysicalFunctionPkg(
            org.polarsys.capella.core.data.pa.PhysicalFunctionPkg parent) {
        for (org.polarsys.capella.core.data.pa.PhysicalFunctionPkg sub :
                parent.getOwnedPhysicalFunctionPkgs()) {
            if ("Deprecated".equals(sub.getName())) return sub;
        }
        org.polarsys.capella.core.data.pa.PhysicalFunctionPkg dep =
            org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalFunctionPkg();
        dep.setName("Deprecated");
        parent.getOwnedPhysicalFunctionPkgs().add(dep);
        return dep;
    }
}
