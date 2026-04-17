package org.capella.mcp.hands.utils;

import java.util.Collection;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.ui.PlatformUI;

/**
 * Helper class for Sirius diagram operations.
 */
public class DiagramHelper {

    public static org.eclipse.sirius.viewpoint.description.RepresentationDescription findDescription(
            org.eclipse.sirius.business.api.session.Session session, EObject target, String descriptionName) {

        System.out.println(
                "[JAVA] \ud83d\udd0d findDescription SEARCHING for: " + descriptionName + " on target: " + target);

        Collection<org.eclipse.sirius.viewpoint.description.Viewpoint> selectedVps = session
                .getSelectedViewpoints(false);
        System.out.println("[JAVA] Active Viewpoints count: " + selectedVps.size());
        for (org.eclipse.sirius.viewpoint.description.Viewpoint vp : selectedVps) {
            System.out.println("[JAVA]   - VP Active: " + vp.getName() + " (" + vp.getLabel() + ")");
        }

        Collection<org.eclipse.sirius.viewpoint.description.RepresentationDescription> descriptions = org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                .getAvailableRepresentationDescriptions(selectedVps, target);

        System.out.println("[JAVA] Available descriptions on target: " + descriptions.size());
        for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : descriptions) {
            System.out.println("[JAVA]   - DESC: name='" + desc.getName() + "', label='" + desc.getLabel() + "'");
            if (descriptionName.equals(desc.getName()) || descriptionName.equals(desc.getLabel())) {
                System.out.println("[JAVA] \u2705 EXACT MATCH found!");
                return desc;
            }
        }

        // Robust fallback: Check if descriptionName is a substring, or try standard
        // Capella names
        for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : descriptions) {
            String name = desc.getName();
            String label = desc.getLabel();
            if ((name != null && name.toLowerCase().contains(descriptionName.toLowerCase())) ||
                    (label != null && label.toLowerCase().contains(descriptionName.toLowerCase()))) {
                System.out.println("[JAVA] \u2705 SUBSTRING MATCH found: " + name);
                return desc;
            }
        }

        System.err.println("[JAVA] \u274c No description found matching: " + descriptionName);
        return null;
    }

    public static org.eclipse.sirius.viewpoint.description.RepresentationDescription findDescriptionInRegistry(
            String viewpointName, String descriptionName) {
        for (org.eclipse.sirius.viewpoint.description.Viewpoint vp : org.eclipse.sirius.business.api.componentization.ViewpointRegistry
                .getInstance().getViewpoints()) {
            if (viewpointName.equals(vp.getName())) {
                for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : vp
                        .getOwnedRepresentations()) {
                    if (descriptionName.equals(desc.getName()) || descriptionName.equals(desc.getLabel())) {
                        return desc;
                    }
                }
            }
        }
        return null;
    }

    public static void refreshAll(org.eclipse.sirius.business.api.session.Session session) {
        // Use syncExec + RecordingCommand so all EMF mutations from Sirius sync
        // happen inside a write transaction, preventing IllegalStateException.
        PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
            org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                    .getTransactionalEditingDomain();
            domain.getCommandStack().execute(
                    new org.eclipse.emf.transaction.RecordingCommand(domain, "Refresh All Diagrams") {
                        @Override
                        protected void doExecute() {
                            for (org.eclipse.sirius.viewpoint.DRepresentation representation : org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                                    .getAllRepresentations(session)) {
                                long t0 = System.nanoTime();
                                org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(representation,
                                        new NullProgressMonitor());
                                MetricsAccumulator.addRefreshNanos(System.nanoTime() - t0);
                            }
                        }
                    });
        });
    }

    public static org.eclipse.sirius.viewpoint.DRepresentation createDiagram(
            org.eclipse.sirius.business.api.session.Session session, EObject root,
            org.eclipse.sirius.viewpoint.description.RepresentationDescription desc, String name) {
        // Guard: if a diagram with this exact name already exists, return it instead of
        // creating another blank duplicate (prevents empty SAB/LAB duplicates when the
        // tool is called multiple times with the same name).
        for (org.eclipse.sirius.viewpoint.DRepresentation existing : org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                .getAllRepresentations(session)) {
            if (name.equals(existing.getName())) {
                System.out.println("[JAVA] ⚠️ Diagram '" + name
                        + "' already exists – reusing existing one instead of creating a duplicate.");
                return existing;
            }
        }
        org.eclipse.sirius.viewpoint.DRepresentation representation = org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                .createRepresentation(name, root, desc, session,
                        new NullProgressMonitor());
        if (representation != null) {
            // Wrap refresh inside a write transaction to prevent IllegalStateException
            final org.eclipse.sirius.viewpoint.DRepresentation finalRep = representation;
            org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                    .getTransactionalEditingDomain();
            domain.getCommandStack().execute(
                    new org.eclipse.emf.transaction.RecordingCommand(domain, "Initial Diagram Refresh") {
                        @Override
                        protected void doExecute() {
                            long t0 = System.nanoTime();
                            org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(finalRep,
                                    new NullProgressMonitor());
                            MetricsAccumulator.addRefreshNanos(System.nanoTime() - t0);
                        }
                    });
        }
        return representation;
    }
}
