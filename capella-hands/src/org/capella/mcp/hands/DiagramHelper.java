package org.capella.mcp.hands;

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
        Collection<org.eclipse.sirius.viewpoint.description.RepresentationDescription> descriptions = org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                .getAvailableRepresentationDescriptions(session.getSelectedViewpoints(false), target);
        for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : descriptions) {
            if (descriptionName.equals(desc.getName()) || descriptionName.equals(desc.getLabel())) {
                return desc;
            }
        }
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
        PlatformUI.getWorkbench().getDisplay().asyncExec(() -> {
            for (org.eclipse.sirius.viewpoint.DRepresentation representation : org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                    .getAllRepresentations(session)) {
                org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(representation,
                        new NullProgressMonitor());
            }
        });
    }

    public static org.eclipse.sirius.viewpoint.DRepresentation createDiagram(
            org.eclipse.sirius.business.api.session.Session session, EObject root,
            org.eclipse.sirius.viewpoint.description.RepresentationDescription desc, String name) {
        org.eclipse.sirius.viewpoint.DRepresentation representation = org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                .createRepresentation(name, root, desc, session,
                        new NullProgressMonitor());
        if (representation != null) {
            org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(representation,
                    new NullProgressMonitor());
        }
        return representation;
    }
}
