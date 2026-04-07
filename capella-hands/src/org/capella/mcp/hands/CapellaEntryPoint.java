package org.capella.mcp.hands;

import org.capella.mcp.hands.delegators.*;
import org.capella.mcp.hands.utils.*;

public class CapellaEntryPoint {

    private final SystemEngineeringDelegator systemEngineeringDelegator = new SystemEngineeringDelegator();
    private final LogicalArchitectureDelegator logicalArchitectureDelegator = new LogicalArchitectureDelegator();
    private final PhysicalArchitectureDelegator physicalArchitectureDelegator = new PhysicalArchitectureDelegator();
    private final InterconnectivityDelegator interconnectivityDelegator = new InterconnectivityDelegator();
    private final TransitionDelegator transitionDelegator = new TransitionDelegator();
    private final DiagramDelegator diagramDelegator = new DiagramDelegator();
    private final TraceabilityDelegator traceabilityDelegator = new TraceabilityDelegator();

    public String ping() {
        return "Pong from modular Capella Hands! \ud83c\udfaf";
    }

    public String mock_testing_python_testbench() {
        String message = "[TESTBENCH] SUCCESS: mock_testing_python_testbench executed successfully!";
        System.out.println(message);
        return message;
    }

    public String getModelInfo() {
        org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
        if (session == null)
            return "STATUS: No managed sessions found.\n" + SessionHelper.listOpenSessions();
        return "STATUS: Active session found: " + session.getID() + "\n" + SessionHelper.listOpenSessions();
    }
    
    public String listOpenSessions() {
        return SessionHelper.listOpenSessions();
    }

    public String openSession(String projectName) {
        try {
            SessionHelper.openSession(projectName);
            return "SUCCESS: Session opened for " + projectName;
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String closeSession(String projectName) {
        try {
            SessionHelper.closeSession(projectName);
            return "SUCCESS: Session closed for " + projectName;
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String createCapellaProject(String projectName) {
        final String[] result = new String[1];
        ExecutionHelper.runSafe(() -> {
            try {
                org.polarsys.capella.core.platform.sirius.ui.project.operations.ProjectSessionCreationHelper helper = new org.polarsys.capella.core.platform.sirius.ui.project.operations.ProjectSessionCreationHelper(
                        true, true);
                helper.createFullProject(projectName, null, java.util.Collections.emptyList(),
                        org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelection.getViewpoints("capella"),
                        new org.eclipse.core.runtime.NullProgressMonitor());
                SessionHelper.setActiveProjectName(projectName);
                result[0] = "SUCCESS: Project '" + projectName + "' created.";
                ExecutionHelper.refreshWorkspace();
            } catch (Exception e) {
                result[0] = "ERROR: " + e.getMessage();
            }
        });
        return result[0];
    }

    // --- System Engineering ---
    public String createSystemActor(String name) {
        return systemEngineeringDelegator.createSystemActor(name);
    }

    public String createSystemComponent(String name) {
        return systemEngineeringDelegator.createSystemComponent(name);
    }

    public String createSystemFunction(String name) {
        return systemEngineeringDelegator.createSystemFunction(name);
    }

    public String allocateSystemFunctionToSystemComponent(String functionName, String componentName) {
        return systemEngineeringDelegator.allocateSystemFunctionToSystemComponent(functionName, componentName);
    }

    // --- Logical Architecture ---
    public String createLogicalComponent(String name) {
        return logicalArchitectureDelegator.createLogicalComponent(name);
    }

    public String listLogicalFunctions() {
        return logicalArchitectureDelegator.listLogicalFunctions();
    }

    public String allocateLogicalFunctionToLogicalComponent(String functionName, String componentName) {
        return logicalArchitectureDelegator.allocateLogicalFunctionToLogicalComponent(functionName, componentName);
    }

    // --- Physical Architecture ---
    public String createPhysicalComponent(String name) {
        return physicalArchitectureDelegator.createPhysicalComponent(name);
    }

    public String createPhysicalActor(String name, String logicalActorName, String diagramName) {
        return physicalArchitectureDelegator.createPhysicalActor(name, logicalActorName, diagramName);
    }

    public String createNodePC(String diagramName, String parentNodeName, String name) {
        return physicalArchitectureDelegator.createNodePC(diagramName, parentNodeName, name);
    }

    public String createBehaviourNodePC(String diagramName, String parentNodeName, String name) {
        return physicalArchitectureDelegator.createBehaviourNodePC(diagramName, parentNodeName, name);
    }

    public String deployBehaviorPcToNodePc(String behaviorNodeName, String nodePcName) {
        return physicalArchitectureDelegator.deployBehaviorPcToNodePc(behaviorNodeName, nodePcName);
    }

    public String createPhysicalFunction(String name) {
        return physicalArchitectureDelegator.createPhysicalFunction(name);
    }

    public String allocatePhysicalFunction(String functionName, String componentName) {
        return physicalArchitectureDelegator.allocatePhysicalFunction(functionName, componentName);
    }

    public String listPhysicalFunctions() {
        return physicalArchitectureDelegator.listPhysicalFunctions();
    }

    public String listPhysicalComponents() {
        return physicalArchitectureDelegator.listPhysicalComponents();
    }

    // --- Interconnectivity ---
    public String createFunctionalExchange(String sourceFunctionName, String targetFunctionName, String exchangeName) {
        return interconnectivityDelegator.createFunctionalExchange(sourceFunctionName, targetFunctionName, exchangeName);
    }

    public String createComponentExchange(String sourceComponentName, String targetComponentName, String exchangeName) {
        return interconnectivityDelegator.createComponentExchange(sourceComponentName, targetComponentName, exchangeName);
    }

    public String createPhysicalLink(String sourceNodeName, String targetNodeName, String linkName) {
        return interconnectivityDelegator.createPhysicalLink(sourceNodeName, targetNodeName, linkName);
    }

    public String allocateFunctionalExchangeToComponentExchange(String functionalExchangeName, String componentExchangeName) {
        return interconnectivityDelegator.allocateFunctionalExchangeToComponentExchange(functionalExchangeName, componentExchangeName);
    }

    // --- Transitions ---
    public String transitionSystemFunctionToLogical(String systemFunctionName) {
        return transitionDelegator.transitionSystemFunctionToLogical(systemFunctionName);
    }

    public String transitionSystemActorToLogical(String actorName) {
        return transitionDelegator.transitionSystemActorToLogical(actorName);
    }

    public String transitionEntireLayer(String direction) {
        return transitionDelegator.transitionEntireLayer(direction);
    }

    public String transitionLogicalActorToPhysical(String actorName) {
        return transitionDelegator.transitionLogicalActorToPhysical(actorName);
    }

    // --- Diagrams ---
    public String refreshOpenDiagrams() {
        return diagramDelegator.refreshOpenDiagrams();
    }

    public String createLogicalArchitectureBlank(String diagramName) {
        return diagramDelegator.createLogicalArchitectureBlank(diagramName);
    }

    public String createLabDiagram(String diagramName, String targetComponentNames) {
        return diagramDelegator.createLabDiagram(diagramName, targetComponentNames);
    }

    public String createSabDiagram(String diagramName, String targetComponentName) {
        return diagramDelegator.createSabDiagram(diagramName, targetComponentName);
    }

    public String createPabDiagram(String diagramName, String targetNodeNames) {
        return diagramDelegator.createPabDiagram(diagramName, targetNodeNames);
    }

    public String createDiagram(String diagramName, String viewpointName, String representationName) {
        return diagramDelegator.createDiagram(diagramName, viewpointName, representationName);
    }

    public String refreshDiagram(String diagramName) {
        return diagramDelegator.refreshDiagram(diagramName);
    }

    public String createPhysicalArchitectureBlank(String diagramName) {
        return diagramDelegator.createPabDiagram(diagramName, "");
    }

    // --- Traceability (validation hygiene) ---
    public String createCapability(String name) {
        return traceabilityDelegator.createCapability(name);
    }

    public String involveActorInCapability(String capabilityName, String actorName) {
        return traceabilityDelegator.involve_actor_in_capability(capabilityName, actorName);
    }

    public String setComponentExchangeKind(String exchangeName, String kindLiteral) {
        return traceabilityDelegator.set_component_exchange_kind(exchangeName, kindLiteral);
    }
}

