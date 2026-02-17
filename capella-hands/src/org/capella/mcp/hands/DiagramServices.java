package org.capella.mcp.hands;

import java.util.Collection;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.diagram.DDiagram;
import org.eclipse.sirius.diagram.DNodeContainer;
import org.eclipse.sirius.diagram.DiagramFactory;
import org.eclipse.sirius.diagram.description.ContainerMapping;
import org.eclipse.sirius.diagram.description.Layer;
import org.eclipse.sirius.viewpoint.DRepresentation;
import org.eclipse.sirius.viewpoint.description.RepresentationElementMapping;

public class DiagramServices {

    public static DDiagram getAbstractDDiagram(Session session, String diagramName) {
        Collection<DRepresentation> representations = org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE
                .getAllRepresentations(session);
        for (DRepresentation representation : representations) {
            if (diagramName.equals(representation.getName()) && representation instanceof DDiagram) {
                return (DDiagram) representation;
            }
        }
        return null;
    }

    private static ContainerMapping findContainerMapping(DDiagram diagram, String mappingName) {
        if (diagram == null || diagram.getDescription() == null)
            return null;

        // Search in Default Layer
        Layer defaultLayer = diagram.getDescription().getDefaultLayer();
        if (defaultLayer != null) {
            for (ContainerMapping cm : defaultLayer.getContainerMappings()) {
                if (mappingName.equals(cm.getName())) {
                    return cm;
                }
            }
        }

        // Search in Additional Layers (if activated?)
        // For simplicity, checking default layer first as PAB_PC is there.
        return null;
    }

    public static void createContainer(Session session, String diagramName, EObject semanticElement,
            String mappingName) {
        final DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null) {
            System.err.println("Diagram not found: " + diagramName);
            return;
        }

        final ContainerMapping mapping = findContainerMapping(diagram, mappingName);
        if (mapping == null) {
            System.err.println("Mapping not found: " + mappingName);
            return;
        }

        // Check if view already exists for this semantic element
        boolean exists = diagram.getOwnedDiagramElements().stream()
                .anyMatch(de -> de.getTarget().equals(semanticElement) && de.getMapping().equals(mapping));

        if (exists) {
            System.out.println("View already exists for " + semanticElement);
            return;
        }

        final DNodeContainer container = DiagramFactory.eINSTANCE.createDNodeContainer();
        container.setTarget(semanticElement);
        container.setActualMapping(mapping);
        container.setVisible(true);

        // Add to diagram
        diagram.getOwnedDiagramElements().add(container);

        // Refresh diagram to update styles, layout, etc.
        org.eclipse.sirius.business.api.dialect.DialectManager.INSTANCE.refresh(diagram, new NullProgressMonitor());
    }
}
