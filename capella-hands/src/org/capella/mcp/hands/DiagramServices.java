package org.capella.mcp.hands;

import java.util.Collection;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.sirius.business.api.dialect.DialectManager;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.diagram.DDiagram;
import org.eclipse.sirius.diagram.DNodeContainer;
import org.eclipse.sirius.diagram.DiagramFactory;
import org.eclipse.sirius.diagram.description.ContainerMapping;
import org.eclipse.sirius.diagram.description.NodeMapping;
import org.eclipse.sirius.diagram.description.Layer;
import org.eclipse.sirius.viewpoint.DRepresentation;
import org.eclipse.sirius.diagram.DNode;

public class DiagramServices {

    public static DDiagram getAbstractDDiagram(Session session, String diagramName) {
        Collection<DRepresentation> representations = DialectManager.INSTANCE.getAllRepresentations(session);
        for (DRepresentation representation : representations) {
            if (diagramName.equals(representation.getName()) && representation instanceof DDiagram) {
                return (DDiagram) representation;
            }
        }
        return null;
    }

    /**
     * Turns off Sirius synchronization on the diagram so that manually-added
     * DNodeContainer/DNode elements are NOT wiped by Sirius's auto-sync at
     * the next transaction commit. Call this INSIDE a write transaction before
     * adding diagram elements.
     */
    public static void unsynchronize(DDiagram diagram) {
        if (diagram == null)
            return;
        org.eclipse.emf.ecore.EStructuralFeature syncFeature = diagram.eClass().getEStructuralFeature("synchronized");
        if (syncFeature != null) {
            diagram.eSet(syncFeature, Boolean.FALSE);
        }
    }

    private static ContainerMapping findContainerMapping(DDiagram diagram, String mappingName) {
        if (diagram == null || diagram.getDescription() == null)
            return null;

        Layer defaultLayer = diagram.getDescription().getDefaultLayer();
        ContainerMapping found = null;

        if (defaultLayer != null) {
            found = findMappingRecursive(defaultLayer.getContainerMappings(), mappingName);
        }

        if (found == null) {
            for (Layer layer : diagram.getDescription().getAdditionalLayers()) {
                found = findMappingRecursive(layer.getContainerMappings(), mappingName);
                if (found != null) {
                    break;
                }
            }
        }

        if (found != null) {
            return found;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Mapping NOT found: '").append(mappingName).append("' in diagram '").append(diagram.getName())
                .append("'. ");
        sb.append("Available container mappings: [");
        if (defaultLayer != null) {
            collectMappingsRecursive(defaultLayer.getContainerMappings(), sb);
        }
        for (Layer layer : diagram.getDescription().getAdditionalLayers()) {
            collectMappingsRecursive(layer.getContainerMappings(), sb);
        }
        sb.append("]");
        throw new RuntimeException(sb.toString());
    }

    public static NodeMapping findNodeMapping(DDiagram diagram, String mappingName) {
        if (diagram == null || diagram.getDescription() == null)
            return null;

        Layer defaultLayer = diagram.getDescription().getDefaultLayer();
        NodeMapping found = null;

        if (defaultLayer != null) {
            found = findNodeMappingRecursive(defaultLayer.getNodeMappings(), mappingName);
            if (found == null) {
                for (ContainerMapping cm : defaultLayer.getContainerMappings()) {
                    found = findNodeMappingInContainerRecursive(cm, mappingName);
                    if (found != null)
                        break;
                }
            }
        }

        if (found == null) {
            for (Layer layer : diagram.getDescription().getAdditionalLayers()) {
                found = findNodeMappingRecursive(layer.getNodeMappings(), mappingName);
                if (found != null)
                    break;
                for (ContainerMapping cm : layer.getContainerMappings()) {
                    found = findNodeMappingInContainerRecursive(cm, mappingName);
                    if (found != null)
                        break;
                }
                if (found != null)
                    break;
            }
        }

        if (found != null) {
            return found;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Node Mapping NOT found: '").append(mappingName).append("' in diagram '").append(diagram.getName())
                .append("'. ");
        throw new RuntimeException(sb.toString());
    }

    private static ContainerMapping findMappingRecursive(java.util.List<ContainerMapping> mappings, String name) {
        for (ContainerMapping cm : mappings) {
            if (name.equals(cm.getName()))
                return cm;

            // Check direct sub-containers
            ContainerMapping sub = findMappingRecursive(cm.getSubContainerMappings(), name);
            if (sub != null)
                return sub;

            // Check reused container mappings
            for (ContainerMapping reused : cm.getReusedContainerMappings()) {
                if (name.equals(reused.getName()))
                    return reused;
            }
        }
        return null;
    }

    private static void collectMappingsRecursive(java.util.List<ContainerMapping> mappings, StringBuilder sb) {
        if (mappings == null)
            return;
        for (ContainerMapping mapping : mappings) {
            sb.append(mapping.getName()).append(", ");
        }
    }

    private static NodeMapping findNodeMappingRecursive(java.util.List<NodeMapping> mappings, String name) {
        if (mappings == null)
            return null;
        for (NodeMapping nm : mappings) {
            if (name.equals(nm.getName()))
                return nm;
        }
        return null;
    }

    private static NodeMapping findNodeMappingInContainerRecursive(ContainerMapping cm, String name) {
        if (cm == null)
            return null;
        if (cm.getSubNodeMappings() != null) {
            for (NodeMapping nm : cm.getSubNodeMappings()) {
                if (name.equals(nm.getName()))
                    return nm;
            }
        }
        // Check REUSED node mappings
        if (cm.getReusedNodeMappings() != null) {
            for (NodeMapping rnm : cm.getReusedNodeMappings()) {
                if (name.equals(rnm.getName()))
                    return rnm;
            }
        }

        if (cm.getSubContainerMappings() != null) {
            for (ContainerMapping subCm : cm.getSubContainerMappings()) {
                NodeMapping found = findNodeMappingInContainerRecursive(subCm, name);
                if (found != null)
                    return found;
            }
        }
        // Check in reused containers as well?
        if (cm.getReusedContainerMappings() != null) {
            for (ContainerMapping rcm : cm.getReusedContainerMappings()) {
                NodeMapping found = findNodeMappingInContainerRecursive(rcm, name);
                if (found != null)
                    return found;
            }
        }
        return null;
    }

    /**
     * Creates a top-level container on the diagram canvas.
     */
    public static org.eclipse.sirius.diagram.DDiagramElement createContainer(Session session, String diagramName,
            EObject semanticElement,
            String mappingName) {
        final DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null) {
            throw new RuntimeException("Diagram not found: " + diagramName);
        }

        final ContainerMapping mapping = findContainerMapping(diagram, mappingName);

        for (org.eclipse.sirius.diagram.DDiagramElement de : diagram.getOwnedDiagramElements()) {
            if (de.getTarget().equals(semanticElement) && de.getMapping().equals(mapping)) {
                return de;
            }
        }

        final DNodeContainer container = DiagramFactory.eINSTANCE.createDNodeContainer();
        container.setTarget(semanticElement);
        container.setActualMapping(mapping);
        container.setVisible(true);

        diagram.getOwnedDiagramElements().add(container);
        return container;
    }

    /**
     * Creates a nested container (component) inside a parent container.
     */
    public static org.eclipse.sirius.diagram.DDiagramElement createContainerNested(Session session, String diagramName,
            EObject parentSemantic,
            EObject childSemantic, String mappingName) {
        final DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null) {
            throw new RuntimeException("Diagram not found: " + diagramName);
        }

        DNodeContainer parentContainer = findParentContainerRecursive(diagram.getOwnedDiagramElements(),
                parentSemantic);

        if (parentContainer == null) {
            throw new RuntimeException("Parent semantic element not found on diagram canvas: " + parentSemantic);
        }

        final ContainerMapping mapping = findContainerMapping(diagram, mappingName);

        for (org.eclipse.sirius.diagram.DDiagramElement de : parentContainer.getOwnedDiagramElements()) {
            if (de.getTarget().equals(childSemantic) && de.getMapping().equals(mapping)) {
                return de;
            }
        }

        final DNodeContainer childContainer = DiagramFactory.eINSTANCE.createDNodeContainer();
        childContainer.setTarget(childSemantic);
        childContainer.setActualMapping(mapping);
        childContainer.setVisible(true);

        parentContainer.getOwnedDiagramElements().add(childContainer);
        return childContainer;
    }

    /**
     * Creates a nested node (function) inside a parent container on the diagram.
     */
    public static org.eclipse.sirius.diagram.DDiagramElement createNodeNested(Session session, String diagramName,
            EObject parentSemantic,
            EObject childSemantic, String mappingName) {
        final DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null) {
            throw new RuntimeException("Diagram not found: " + diagramName);
        }

        DNodeContainer parentContainer = findParentContainerRecursive(diagram.getOwnedDiagramElements(),
                parentSemantic);

        if (parentContainer == null) {
            throw new RuntimeException(
                    "ERROR: Parent semantic element not found on diagram canvas: " + parentSemantic);
        }

        final NodeMapping mapping = findNodeMapping(diagram, mappingName);

        for (org.eclipse.sirius.diagram.DDiagramElement de : parentContainer.getOwnedDiagramElements()) {
            if (de.getTarget().equals(childSemantic) && de.getMapping().equals(mapping)) {
                return de;
            }
        }

        final DNode childNode = DiagramFactory.eINSTANCE.createDNode();
        childNode.setTarget(childSemantic);
        childNode.setActualMapping(mapping);
        childNode.setVisible(true);

        parentContainer.getOwnedDiagramElements().add(childNode);
        return childNode;
    }

    /**
     * Forces a full Sirius synchronization and layout pass on the given diagram.
     * This is required to make manually-added diagram elements visible on screen.
     */
    public static void forceRefreshDiagram(Session session, String diagramName) {
        final DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null)
            return;
        DialectManager.INSTANCE.refresh(diagram, new NullProgressMonitor());
    }

    private static DNodeContainer findParentContainerRecursive(
            java.util.List<org.eclipse.sirius.diagram.DDiagramElement> elements, EObject semanticTarget) {
        for (org.eclipse.sirius.diagram.DDiagramElement de : elements) {
            if (de instanceof DNodeContainer && de.getTarget() != null && de.getTarget().equals(semanticTarget)) {
                return (DNodeContainer) de;
            }
            if (de instanceof DNodeContainer) {
                DNodeContainer found = findParentContainerRecursive(((DNodeContainer) de).getOwnedDiagramElements(),
                        semanticTarget);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
