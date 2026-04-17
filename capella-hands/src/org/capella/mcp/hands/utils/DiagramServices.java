package org.capella.mcp.hands.utils;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.sirius.business.api.dialect.DialectManager;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.diagram.DDiagram;
import org.eclipse.sirius.diagram.DNodeContainer;
import org.eclipse.sirius.diagram.DDiagramElement;
import org.eclipse.sirius.diagram.DEdge;
import org.eclipse.sirius.diagram.DNode;
import org.eclipse.sirius.diagram.AbstractDNode;
import org.eclipse.sirius.diagram.EdgeTarget;
import org.eclipse.sirius.diagram.description.ContainerMapping;
import org.eclipse.sirius.diagram.description.NodeMapping;
import org.eclipse.sirius.diagram.description.EdgeMapping;
import org.eclipse.sirius.diagram.description.Layer;
import org.eclipse.sirius.diagram.description.EdgeMappingImport;
import org.eclipse.sirius.diagram.description.DiagramElementMapping;
import org.eclipse.sirius.diagram.description.DiagramDescription;
import org.eclipse.sirius.viewpoint.DRepresentation;
import org.eclipse.sirius.viewpoint.description.RepresentationDescription;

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
     * Helper to get the semantic target of a diagram using Generic EMF access.
     */
    public static EObject getDiagramTarget(DDiagram diagram) {
        if (diagram == null)
            return null;
        EStructuralFeature feature = diagram.eClass().getEStructuralFeature("target");
        if (feature != null) {
            Object res = diagram.eGet(feature);
            if (res instanceof EObject)
                return (EObject) res;
        }
        return null;
    }

    /**
     * Turns off Sirius synchronization on the diagram.
     */
    public static void unsynchronize(DDiagram diagram) {
        if (diagram == null)
            return;
        EStructuralFeature syncFeature = diagram.eClass().getEStructuralFeature("synchronized");
        if (syncFeature != null) {
            diagram.eSet(syncFeature, Boolean.FALSE);
        }
    }

    /**
     * Lists all available mappings in the diagram to help debug mapping selection.
     */
    public static void listAvailableMappings(DDiagram diagram) {
        if (diagram == null || diagram.getDescription() == null)
            return;
        System.out.println("[JAVA] \ud83d\udcc3 Listing available mappings for: " + diagram.getDescription().getName());
        Layer defaultLayer = diagram.getDescription().getDefaultLayer();
        if (defaultLayer != null) {
            System.out.println("[JAVA]   - Default Layer: " + defaultLayer.getName());
            listMappings(defaultLayer);
        }
        for (Layer layer : diagram.getDescription().getAdditionalLayers()) {
            System.out.println("[JAVA]   - Additional Layer: " + layer.getName());
            listMappings(layer);
        }
    }

    private static void listMappings(Layer layer) {
        for (ContainerMapping cm : layer.getContainerMappings()) {
            System.out.println("[JAVA]     - [Container] " + cm.getName());
            listSubMappings(cm, "      ");
        }
        for (NodeMapping nm : layer.getNodeMappings()) {
            System.out.println("[JAVA]     - [Node] " + nm.getName());
        }
        for (EdgeMapping em : layer.getEdgeMappings()) {
            System.out.println("[JAVA]     - [Edge] " + em.getName());
        }
    }

    private static void listSubMappings(ContainerMapping cm, String indent) {
        for (ContainerMapping sub : cm.getSubContainerMappings()) {
            System.out.println("[JAVA] " + indent + "- [SubContainer] " + sub.getName());
            listSubMappings(sub, indent + "  ");
        }
        for (NodeMapping nm : cm.getSubNodeMappings()) {
            System.out.println("[JAVA] " + indent + "- [SubNode] " + nm.getName());
        }
    }

    /**
     * Utility to create or attach a style to a diagram element.
     */
    public static void initializeStyle(DDiagramElement element, DiagramElementMapping mapping) {
        if (element == null || mapping == null)
            return;

        if (element instanceof DEdge && mapping instanceof EdgeMapping) {
            org.eclipse.sirius.diagram.EdgeStyle style = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE
                    .createEdgeStyle();
            ((DEdge) element).setOwnedStyle(style);
        } else if (element instanceof DNodeContainer && mapping instanceof ContainerMapping) {
            org.eclipse.sirius.diagram.ContainerStyle style = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE
                    .createFlatContainerStyle();
            ((DNodeContainer) element).setOwnedStyle(style);
        } else if (element instanceof DNode && mapping instanceof NodeMapping) {
            // Use a Square instead of Dot for better visibility and set defaults
            org.eclipse.sirius.diagram.Square style = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE
                    .createSquare();
            style.setWidth(12); // Significantly larger size 
            String targetName = "unknown";
            org.eclipse.emf.ecore.EObject target = element.getTarget();
            if (target != null) {
                try {
                    org.eclipse.emf.ecore.EStructuralFeature nameFeature = target.eClass().getEStructuralFeature("name");
                    if (nameFeature != null) {
                        Object val = target.eGet(nameFeature);
                        if (val != null) targetName = val.toString();
                    }
                } catch (Exception e) { /* ignore reflective errors */ }
            }
            System.out.println("[JAVA] 🎨 Initialized Square style for DNode: " + targetName + " (Mapping: " + mapping.getName() + ")");
        }
    }

    public static ContainerMapping findContainerMapping(DDiagram diagram, String mappingName, boolean silent) {
        if (diagram == null || diagram.getDescription() == null)
            return null;
        Layer defaultLayer = diagram.getDescription().getDefaultLayer();
        ContainerMapping found = null;
        java.util.Set<ContainerMapping> visited = new java.util.HashSet<>();

        if (defaultLayer != null)
            found = findMappingCombined(defaultLayer, mappingName, visited);
        if (found == null) {
            for (Layer layer : diagram.getDescription().getAdditionalLayers()) {
                found = findMappingCombined(layer, mappingName, visited);
                if (found != null)
                    break;
            }
        }
        if (found == null && !silent) {
            System.out.println("[JAVA] INFO: Mapping NOT found: '" + mappingName + "'");
        }
        return found;
    }

    private static ContainerMapping findMappingCombined(Layer layer, String name,
            java.util.Set<ContainerMapping> visited) {
        ContainerMapping found = findMappingRecursive(layer.getContainerMappings(), name, visited);
        if (found != null)
            return found;

        for (ContainerMapping cm : layer.getContainerMappings()) {
            if (isMappingImport(cm)) {
                EObject imp = getImportedMapping(cm);
                if (imp instanceof ContainerMapping && name.equals(((ContainerMapping) imp).getName())) {
                    return (ContainerMapping) imp;
                }
            }
        }
        for (DiagramElementMapping dem : layer.getReusedMappings()) {
            if (dem instanceof ContainerMapping && name.equals(dem.getName()))
                return (ContainerMapping) dem;
        }
        return null;
    }

    private static ContainerMapping findMappingRecursive(java.util.List<ContainerMapping> mappings, String name,
            java.util.Set<ContainerMapping> visited) {
        if (mappings == null)
            return null;
        for (ContainerMapping cm : mappings) {
            if (!visited.add(cm))
                continue;
            if (name.equals(cm.getName()))
                return cm;
            ContainerMapping sub = findMappingRecursive(cm.getSubContainerMappings(), name, visited);
            if (sub != null)
                return sub;
        }
        return null;
    }

    public static NodeMapping findNodeMapping(DDiagram diagram, String mappingName, boolean silent) {
        if (diagram == null || diagram.getDescription() == null)
            return null;
        Layer defaultLayer = diagram.getDescription().getDefaultLayer();
        NodeMapping found = null;
        java.util.Set<ContainerMapping> visited = new java.util.HashSet<>();

        if (defaultLayer != null)
            found = findNodeMappingCombined(defaultLayer, mappingName, visited);
        if (found == null) {
            for (Layer layer : diagram.getDescription().getAdditionalLayers()) {
                found = findNodeMappingCombined(layer, mappingName, visited);
                if (found != null)
                    break;
            }
        }
        if (found == null && !silent) {
            System.out.println("[JAVA] INFO: Node Mapping NOT found: '" + mappingName + "'");
        }
        return found;
    }

    private static NodeMapping findNodeMappingCombined(Layer layer, String name,
            java.util.Set<ContainerMapping> visited) {
        NodeMapping found = findNodeMappingRecursive(layer.getNodeMappings(), name);
        if (found != null)
            return found;

        for (ContainerMapping cm : layer.getContainerMappings()) {
            found = findNodeMappingInContainerRecursive(cm, name, visited);
            if (found != null)
                return found;
        }
        for (NodeMapping nm : layer.getNodeMappings()) {
            if (isMappingImport(nm)) {
                EObject imp = getImportedMapping(nm);
                if (imp instanceof NodeMapping && name.equals(((NodeMapping) imp).getName()))
                    return (NodeMapping) imp;
            }
        }
        for (DiagramElementMapping dem : layer.getReusedMappings()) {
            if (dem instanceof NodeMapping && name.equals(dem.getName()))
                return (NodeMapping) dem;
        }
        return null;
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

    private static NodeMapping findNodeMappingInContainerRecursive(ContainerMapping cm, String name,
            java.util.Set<ContainerMapping> visited) {
        if (cm == null || !visited.add(cm))
            return null;
        for (NodeMapping nm : cm.getSubNodeMappings()) {
            if (name.equals(nm.getName()))
                return nm;
            if (isMappingImport(nm)) {
                EObject imp = getImportedMapping(nm);
                if (imp instanceof NodeMapping && name.equals(((NodeMapping) imp).getName()))
                    return (NodeMapping) imp;
            }
        }
        for (ContainerMapping subCm : cm.getSubContainerMappings()) {
            NodeMapping found = findNodeMappingInContainerRecursive(subCm, name, visited);
            if (found != null)
                return found;
        }
        return null;
    }

    public static org.eclipse.sirius.diagram.DDiagramElement createContainer(Session session, String diagramName,
            EObject semanticElement, String mappingName) {
        return createContainerNested(session, diagramName, null, semanticElement, mappingName);
    }

    public static org.eclipse.sirius.diagram.DNodeContainer createContainerNested(Session session, String diagramName,
            EObject parentSemantic, EObject elementSemantic, String mappingName) {
        DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null)
            return null;

        DDiagramElement parentDE = (parentSemantic != null)
                ? findDiagramElementRecursive(diagram.getOwnedDiagramElements(), parentSemantic)
                : null;

        ContainerMapping mapping = findContainerMapping(diagram, mappingName, true);
        if (mapping == null) {
            String[] fallbacks = {
                    // SAB (System Architecture Blank) correct mapping names
                    "System System", "CA System Node", "System Actors", "CA Actor",
                    // Legacy / alternate SAB names tried next
                    "System", "SAB System", "SAB_System", "SAB System Component", "System Component",
                    // LAB mapping names
                    "Logical Component", "LAB Logical Component", "LAB Logical System", "Logical System",
                    // PAB mapping names
                    "Physical Component", "PAB Physical Component", "PAB_PhysicalComponent",
                    // Generic actor names
                    "Actor", "SAB Actor", "LAB Logical Actor", "LAB_Actor"
            };
            for (String f : fallbacks) {
                mapping = findContainerMapping(diagram, f, true);
                if (mapping != null) {
                    System.out.println(
                            "[JAVA] \u2705 Found Mapping Fallback: '" + f + "' for requested '" + mappingName + "'");
                    break;
                }
            }
        }

        if (mapping == null) {
            System.err.println("[JAVA] \274c FAILED to find mapping '" + mappingName + "'. No fallback worked.");
            listAvailableMappings(diagram);
            return null;
        }

        DDiagramElement existing = findDiagramElementRecursive(diagram.getOwnedDiagramElements(), elementSemantic);
        if (existing instanceof DNodeContainer)
            return (DNodeContainer) existing;

        DNodeContainer container = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE.createDNodeContainer();
        container.setTarget(elementSemantic);
        container.setActualMapping(mapping);
        container.setVisible(true);
        initializeStyle(container, mapping);

        if (parentDE instanceof DNodeContainer) {
            System.out.println(
                    "[JAVA] \ud83d\udce6 Nesting '" + mappingName + "' inside Container of: " + parentSemantic);
            ((DNodeContainer) parentDE).getOwnedDiagramElements().add(container);
        } else {
            System.out.println("[JAVA] \ud83d\udce6 Adding '" + mappingName + "' to Diagram Root");
            diagram.getOwnedDiagramElements().add(container);
        }
        return container;
    }

    public static DNode createNodeNestedInContainer(Session session, String diagramName,
            DNodeContainer parentContainer, EObject elementSemantic, String mappingName) {
        DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null)
            return null;

        NodeMapping mapping = findNodeMapping(diagram, mappingName, true);
        if (mapping == null) {
            String[] fallbacks = {
                    "CA System Function", "CA System Node",
                    "System Function", "SAB System Function", "SAB_SystemFunction", "SystemFunction",
                    "Logical Function", "LAB Logical Function", "LAB_LogicalFunction", "LogicalFunction",
                    "Physical Function", "PAB Physical Function", "PAB_PhysicalFunction",
                    "Function", "Abstract Function", "Actor", "SAB Actor", "SAB System Actor"
            };
            for (String f : fallbacks) {
                mapping = findNodeMapping(diagram, f, true);
                if (mapping != null) break;
            }
        }

        if (mapping == null) return null;

        DDiagramElement existing = findDiagramElementRecursive(diagram.getOwnedDiagramElements(), elementSemantic);
        if (existing instanceof DNode) return (DNode) existing;

        DNode node = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE.createDNode();
        node.setTarget(elementSemantic);
        node.setActualMapping(mapping);
        node.setVisible(true);
        initializeStyle(node, mapping);

        System.out.println("[JAVA] 📍 Nesting Node '" + mappingName + "' inside PROVIDED Container");
        parentContainer.getOwnedDiagramElements().add(node);
        
        return node;
    }

    public static DNode createNodeNested(Session session, String diagramName,
            EObject parentSemantic, EObject elementSemantic, String mappingName) {
        DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null)
            return null;

        DDiagramElement parentDE = (parentSemantic != null)
                ? findDiagramElementRecursive(diagram.getOwnedDiagramElements(), parentSemantic)
                : null;

        NodeMapping mapping = findNodeMapping(diagram, mappingName, true);
        if (mapping == null) {
            String[] fallbacks = {
                    // SAB correct sub-node mapping names (SubNode inside System System / System Actors)
                    "CA System Function", "CA System Node",
                    // Legacy / alternate SAB names
                    "System Function", "SAB System Function", "SAB_SystemFunction", "SystemFunction",
                    // LAB mapping names
                    "Logical Function", "LAB Logical Function", "LAB_LogicalFunction", "LogicalFunction",
                    // PAB mapping names
                    "Physical Function", "PAB Physical Function", "PAB_PhysicalFunction",
                    // Generic
                    "Function", "Abstract Function", "Actor", "SAB Actor", "SAB System Actor"
            };
            for (String f : fallbacks) {
                mapping = findNodeMapping(diagram, f, true);
                if (mapping != null) {
                    System.out.println("[JAVA] \u2705 Found Node Mapping Fallback: '" + f + "' for requested '"
                            + mappingName + "'");
                    break;
                }
            }
        }

        if (mapping == null) {
            System.err.println("[JAVA] \u274c FAILED to find Node mapping '" + mappingName + "'. No fallback worked.");
            listAvailableMappings(diagram);
            return null;
        }

        DDiagramElement existing = findDiagramElementRecursive(diagram.getOwnedDiagramElements(), elementSemantic);
        if (existing instanceof DNode)
            return (DNode) existing;

        DNode node = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE.createDNode();
        node.setTarget(elementSemantic);
        node.setActualMapping(mapping);
        node.setVisible(true);
        initializeStyle(node, mapping);

        if (parentDE instanceof DNodeContainer) {
            System.out.println(
                    "[JAVA] \ud83d\udccd Nesting Node '" + mappingName + "' inside Container of: " + parentSemantic);
            ((DNodeContainer) parentDE).getOwnedDiagramElements().add(node);
        } else {
            System.out.println("[JAVA] \ud83d\udccd Adding Node '" + mappingName + "' to Diagram Root");
            diagram.getOwnedDiagramElements().add(node);
        }
        return node;
    }

    public static DNode createBorderNode(Session session, String diagramName,
            EObject parentSemantic, EObject portSemantic, String mappingName) {
        final DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null)
            return null;

        DDiagramElement parentDE = findDiagramElementRecursive(diagram.getOwnedDiagramElements(), parentSemantic);
        if (!(parentDE instanceof AbstractDNode))
            return null;

        AbstractDNode parentNode = (AbstractDNode) parentDE;
        NodeMapping mapping = findNodeMapping(diagram, mappingName, true);
        if (mapping == null)
            return null;

        for (DNode node : parentNode.getOwnedBorderedNodes()) {
            if (node.getTarget().equals(portSemantic))
                return node;
        }

        DNode borderNode = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE.createDNode();
        borderNode.setTarget(portSemantic);
        borderNode.setActualMapping(mapping);
        borderNode.setVisible(true);
        initializeStyle(borderNode, mapping);
        parentNode.getOwnedBorderedNodes().add(borderNode);
        return borderNode;
    }

    public static DEdge createEdge(Session session, String diagramName,
            EObject sourceSemantic, EObject targetSemantic, EObject semanticExchange, String mappingName) {
        final DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null)
            return null;

        EdgeMapping mapping = findEdgeMapping(diagram, mappingName, true);
        if (mapping == null) {
            if (mappingName.contains("Functional Exchange")) {
                String[] fallbacks = { "Functional Exchange", "CA DataFlow between Function",
                        "LAB DataFlow between Function", "SAB FunctionalExchange", "LAB FunctionalExchange",
                        "FunctionalExchange" };
                for (String f : fallbacks) {
                    mapping = findEdgeMapping(diagram, f, true);
                    if (mapping != null)
                        break;
                }
            } else if (mappingName.contains("Component Exchange")) {
                String[] fallbacks = { "Component Exchange", "LAB ComponentExchange", "PAB_ComponentExchange" };
                for (String f : fallbacks) {
                    mapping = findEdgeMapping(diagram, f, true);
                    if (mapping != null)
                        break;
                }
            }
        }
        if (mapping == null)
            mapping = findEdgeMapping(diagram, mappingName, false);

        DDiagramElement sourceDE = findDiagramElementRecursive(diagram.getOwnedDiagramElements(), sourceSemantic);
        DDiagramElement targetDE = findDiagramElementRecursive(diagram.getOwnedDiagramElements(), targetSemantic);

        // STRICT DEDUPLICATION: Check if this exchange already has an edge
        for (DEdge edge : diagram.getEdges()) {
            if (edge.getTarget() != null && edge.getTarget().equals(semanticExchange))
                return edge;
            
            // Also check if there's already an edge between exactly these nodes/ports
            if (sourceDE != null && targetDE != null && 
                edge.getSourceNode() != null && edge.getSourceNode().equals(sourceDE) &&
                edge.getTargetNode() != null && edge.getTargetNode().equals(targetDE)) {
                return edge;
            }
        }

        if (sourceDE == null || targetDE == null) {
            String srcName = (sourceSemantic instanceof org.polarsys.capella.common.data.modellingcore.AbstractNamedElement) ? ((org.polarsys.capella.common.data.modellingcore.AbstractNamedElement)sourceSemantic).getName() : sourceSemantic.toString();
            String tgtName = (targetSemantic instanceof org.polarsys.capella.common.data.modellingcore.AbstractNamedElement) ? ((org.polarsys.capella.common.data.modellingcore.AbstractNamedElement)targetSemantic).getName() : targetSemantic.toString();
            
            // AVOID "Box-to-Box" fallback if synchronization is likely to create Ports later.
            // Log it so we know why it's missing.
            System.err.println("[JAVA] ⚠️ SKIPPING manual edge '" + mappingName + "': Missing diagram node for Source=" + srcName + " or Target=" + tgtName + 
                               " (Sirius sync might create it later)");
            return null;
        }

        DEdge edge = org.eclipse.sirius.diagram.DiagramFactory.eINSTANCE.createDEdge();
        edge.setTarget(semanticExchange);
        edge.setActualMapping(mapping);
        edge.setSourceNode((EdgeTarget) sourceDE);
        edge.setTargetNode((EdgeTarget) targetDE);
        edge.setVisible(true);
        initializeStyle(edge, mapping);

        try {
            diagram.getEdges().add(edge);
        } catch (Exception e) {
            diagram.getOwnedDiagramElements().add(edge);
        }
        return edge;
    }

    private static EdgeMapping findEdgeMapping(DDiagram diagram, String mappingName, boolean silent) {
        if (diagram == null || diagram.getDescription() == null)
            return null;
        Layer defaultLayer = diagram.getDescription().getDefaultLayer();
        EdgeMapping found = null;
        if (defaultLayer != null)
            found = findEdgeMappingCombined(defaultLayer, mappingName);
        if (found == null) {
            for (Layer layer : diagram.getDescription().getAdditionalLayers()) {
                found = findEdgeMappingCombined(layer, mappingName);
                if (found != null)
                    break;
            }
        }
        return found;
    }

    private static EdgeMapping findEdgeMappingCombined(Layer layer, String name) {
        for (EdgeMapping em : layer.getEdgeMappings()) {
            if (name.equals(em.getName()))
                return em;
        }
        for (EdgeMappingImport emi : layer.getEdgeMappingImports()) {
            if (name.equals(emi.getName()))
                return (EdgeMapping) emi.getImportedMapping();
        }
        for (DiagramElementMapping dem : layer.getReusedMappings()) {
            if (dem instanceof EdgeMapping && name.equals(dem.getName()))
                return (EdgeMapping) dem;
        }
        return null;
    }

    public static void forceRefreshDiagram(Session session, String diagramName) {
        DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram != null) {
            long t0 = System.nanoTime();
            DialectManager.INSTANCE.refresh(diagram, new NullProgressMonitor());
            MetricsAccumulator.addRefreshNanos(System.nanoTime() - t0);
        }
    }

    public static DDiagramElement findDiagramElementRecursive(java.util.List<DDiagramElement> elements,
            EObject target) {
        if (elements == null || target == null)
            return null;
        for (DDiagramElement de : elements) {
            // Diagnostic logging
            // System.out.println("[JAVA] 🔍 Comparing DE: " + de.getName() + " (Target: " + de.getTarget() + ") with WANTED: " + target);
            
            if (de.getTarget() != null && de.getTarget().equals(target))
                return de;
            if (de instanceof AbstractDNode) {
                for (DNode border : ((AbstractDNode) de).getOwnedBorderedNodes()) {
                    if (border.getTarget() != null && border.getTarget().equals(target))
                        return border;
                }
            }
            if (de instanceof DNodeContainer) {
                // System.out.println("[JAVA]    -> Recursing into Container: " + de.getName());
                DDiagramElement found = findDiagramElementRecursive(((DNodeContainer) de).getOwnedDiagramElements(),
                        target);
                if (found != null)
                    return found;
            }
        }
        return null;
    }

    public static void dumpMappings(Session session, String diagramName, String filepath) {
        DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null) return;
        try (java.io.FileWriter fw = new java.io.FileWriter(filepath)) {
            java.util.List<Layer> allLayers = new java.util.ArrayList<>();
            if (diagram.getDescription().getDefaultLayer() != null) {
                allLayers.add(diagram.getDescription().getDefaultLayer());
            }
            allLayers.addAll(diagram.getDescription().getAdditionalLayers());

            for (Layer layer : allLayers) {
                fw.write("Layer: " + layer.getName() + "\\n");
                for (ContainerMapping mapping : layer.getContainerMappings()) {
                    dumpMappingRecursive(fw, mapping, "  ");
                }
            }
        } catch (Exception e) {}
    }

    private static void dumpMappingRecursive(java.io.FileWriter fw, org.eclipse.sirius.diagram.description.ContainerMapping mapping, String indent) throws java.io.IOException {
        fw.write(indent + "ContainerMapping: " + mapping.getName() + " (Label: " + mapping.getLabel() + ")\\n");
        for (org.eclipse.sirius.diagram.description.ContainerMapping sub : mapping.getSubContainerMappings()) {
            fw.write(indent + "  [Sub] ");
            dumpMappingRecursive(fw, sub, indent + "  ");
        }
        for (org.eclipse.sirius.diagram.description.ContainerMapping reused : mapping.getReusedContainerMappings()) {
            fw.write(indent + "  [Reused] ContainerMapping: " + reused.getName() + " (Label: " + reused.getLabel() + ")\\n");
        }
    }

    public static void visualizeExistingExchanges(Session session, String diagramName) {
        DDiagram diagram = getAbstractDDiagram(session, diagramName);
        if (diagram == null)
            return;
        for (org.eclipse.emf.ecore.resource.Resource res : session.getSemanticResources()) {
            org.eclipse.emf.common.util.TreeIterator<EObject> it = res.getAllContents();
            while (it.hasNext()) {
                EObject obj = it.next();
                if (obj instanceof org.polarsys.capella.core.data.fa.FunctionalExchange) {
                    org.polarsys.capella.core.data.fa.FunctionalExchange fe = (org.polarsys.capella.core.data.fa.FunctionalExchange) obj;
                    createEdge(session, diagramName, fe.getSource(), fe.getTarget(), fe, "Functional Exchange");
                } else if (obj instanceof org.polarsys.capella.core.data.fa.ComponentExchange) {
                    org.polarsys.capella.core.data.fa.ComponentExchange ce = (org.polarsys.capella.core.data.fa.ComponentExchange) obj;
                    createEdge(session, diagramName, ce.getSource(), ce.getTarget(), ce, "Component Exchange");
                }
            }
        }
    }

    private static boolean isMappingImport(EObject mapping) {
        if (mapping == null)
            return false;
        return mapping.eClass().getName().endsWith("MappingImport");
    }

    private static EObject getImportedMapping(EObject mapping) {
        if (mapping == null)
            return null;
        EStructuralFeature feature = mapping.eClass().getEStructuralFeature("importedMapping");
        if (feature != null) {
            Object val = mapping.eGet(feature);
            if (val instanceof EObject)
                return (EObject) val;
        }
        return null;
    }
}
