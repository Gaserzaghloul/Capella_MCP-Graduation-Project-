package org.capella.mcp.hands;

import org.capella.mcp.hands.delegators.*;
import org.capella.mcp.hands.utils.*;
import java.util.List;
import java.util.ArrayList;

public class CapellaEntryPoint {

    private final SystemEngineeringDelegator systemEngineeringDelegator = new SystemEngineeringDelegator();
    private final LogicalArchitectureDelegator logicalArchitectureDelegator = new LogicalArchitectureDelegator();
    private final PhysicalArchitectureDelegator physicalArchitectureDelegator = new PhysicalArchitectureDelegator();
    private final InterconnectivityDelegator interconnectivityDelegator = new InterconnectivityDelegator();
    private final TransitionDelegator transitionDelegator = new TransitionDelegator();
    private final DiagramDelegator diagramDelegator = new DiagramDelegator();
    private final TraceabilityDelegator traceabilityDelegator = new TraceabilityDelegator();
    private final ValidationDelegator validationDelegator = new ValidationDelegator();

    private interface DelegatorCall {
        String call();
    }

    private String timedExecute(String toolName, DelegatorCall delegator) {
        // Reset accumulators before each tool call
        MetricsAccumulator.reset();

        long start = System.currentTimeMillis();
        String result;
        try {
            result = delegator.call();
        } catch (Exception e) {
            result = "ERROR: " + e.getMessage();
        }
        long totalDuration = System.currentTimeMillis() - start;
        
        // Read REAL measurements from the accumulator (nanoTime-based)
        long lockMs  = Math.round(MetricsAccumulator.getLockMs());
        long refreshMs = Math.round(MetricsAccumulator.getRefreshMs());
        long logicMs = Math.round(MetricsAccumulator.getLogicMs());

        // Ensure result is not null to avoid NPE during replacement
        String safeResult = (result != null) ? result : "SUCCESS";

        // Return a structured JSON string
        return String.format("{\"tool\": \"%s\", \"duration_ms\": %d, \"lock_ms\": %d, \"logic_ms\": %d, \"refresh_ms\": %d, \"result\": \"%s\"}", 
            toolName, totalDuration, lockMs, logicMs, refreshMs, safeResult.replace("\"", "\\\"").replace("\n", "\\n"));
    }

    // ── BATCH MODE ────────────────────────────────────────────────────────────
    public String beginBatch() {
        ExecutionHelper.beginBatch();
        return "SUCCESS: BATCH_BEGIN";
    }

    public String endBatch() {
        return ExecutionHelper.endBatch(false);
    }

    public String endBatch(boolean skipRefresh) {
        return ExecutionHelper.endBatch(skipRefresh);
    }

    private static final java.util.Map<String, java.lang.reflect.Method> METHOD_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    private java.lang.reflect.Method getCachedMethod(String name, Class<?>[] argTypes) throws Exception {
        String key = name + java.util.Arrays.toString(argTypes);
        java.lang.reflect.Method m = METHOD_CACHE.get(key);
        if (m == null) {
            m = this.getClass().getMethod(name, argTypes);
            METHOD_CACHE.put(key, m);
        }
        return m;
    }

    @SuppressWarnings("rawtypes")
    public String executeBatchCalls(java.util.List methodNames, java.util.List allArgs, boolean skipRefresh) {
        List<String> resultsMetadata = new ArrayList<>();
        ExecutionHelper.beginBatch();
        try {
            for (int i = 0; i < methodNames.size(); i++) {
                String methodName = (String) methodNames.get(i);
                java.util.List rawArgs = (java.util.List) allArgs.get(i);
                
                Object[] invokeArgs = new Object[rawArgs.size()];
                Class<?>[] argTypes = new Class<?>[rawArgs.size()];
                for (int j = 0; j < rawArgs.size(); j++) {
                    invokeArgs[j] = rawArgs.get(j) != null ? rawArgs.get(j).toString() : null;
                    argTypes[j] = String.class;
                }
                
                String meta;
                try {
                    java.lang.reflect.Method m = getCachedMethod(methodName, argTypes);
                    Object res = m.invoke(this, invokeArgs);
                    meta = res != null ? res.toString() : "";
                } catch (Exception e) {
                    String errMessage = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
                    if (errMessage == null) errMessage = "Unknown error";
                    meta = String.format("{\"tool\": \"%s\", \"duration_ms\": 0, \"lock_ms\": 0, \"logic_ms\": 0, \"refresh_ms\": 0, \"result\": \"ERROR: %s\"}",
                            methodName, errMessage.replace("\"", "\\\"").replace("\n", "\\n"));
                }
                resultsMetadata.add(meta);
                
                // Fail-fast if result inside JSON is an error
                if (meta.contains("\"result\": \"ERROR") || meta.contains("\"result\": \"FATAL")) {
                    break;
                }
            }
            // Join JSON array manually to avoid deps
            return "[" + String.join(",", resultsMetadata) + "]";
        } finally {
            ExecutionHelper.endBatch(skipRefresh);
        }
    }

    public String forceEndBatch() {
        return ExecutionHelper.forceEndBatch();
    }

    public String ping() {
        return "Pong from modular Capella Hands! \ud83c\udfaf";
    }

    public String mock_testing_python_testbench() {
        return "SUCCESS: mock_testing_python_testbench";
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
        return timedExecute("open_session", () -> {
            try {
                SessionHelper.openSession(projectName);
                return "SUCCESS: Session opened for " + projectName;
            } catch (Exception e) {
                return "ERROR: " + e.getMessage();
            }
        });
    }

    public String closeSession(String projectName) {
        return timedExecute("close_session", () -> {
            try {
                SessionHelper.closeSession(projectName);
                return "SUCCESS: Session closed for " + projectName;
            } catch (Exception e) {
                return "ERROR: " + e.getMessage();
            }
        });
    }

    public String createCapellaProject(String projectName) {
        return timedExecute("create_project", () -> {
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
                    // NOTE: refreshWorkspace() removed — open_session triggers its own refresh,
                    // and createFullProject already writes files to disk synchronously.
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        });
    }

    // --- System Engineering ---
    public String createSystemActor(String name) {
        return timedExecute("create_system_actor", () -> systemEngineeringDelegator.createSystemActor(name));
    }

    public String createSystemComponent(String name) {
        return systemEngineeringDelegator.createSystemComponent(name);
    }

    public String createSystemFunction(String name) {
        return timedExecute("create_system_function", () -> systemEngineeringDelegator.createSystemFunction(name));
    }

    public String allocateSystemFunctionToSystemComponent(String functionName, String componentName) {
        return timedExecute("allocate_system_function", () -> systemEngineeringDelegator.allocateSystemFunctionToSystemComponent(functionName, componentName));
    }

    // --- Logical Architecture ---
    public String createLogicalComponent(String name) {
        return timedExecute("create_logical_component", () -> logicalArchitectureDelegator.createLogicalComponent(name));
    }

    public String listLogicalFunctions() {
        return timedExecute("list_logical_functions", () -> logicalArchitectureDelegator.listLogicalFunctions());
    }

    public String allocateLogicalFunctionToLogicalComponent(String functionName, String componentName) {
        return timedExecute("allocate_logical_function", () -> logicalArchitectureDelegator.allocateLogicalFunctionToLogicalComponent(functionName, componentName));
    }

    // --- Physical Architecture ---
    public String createPhysicalComponent(String name) {
        return timedExecute("create_physical_component", () -> physicalArchitectureDelegator.createPhysicalComponent(name));
    }

    public String createPhysicalActor(String name, String logicalActorName, String diagramName) {
        return timedExecute("create_physical_actor", () -> physicalArchitectureDelegator.createPhysicalActor(name, logicalActorName, diagramName));
    }

    public String createNodePC(String diagramName, String parentNodeName, String name) {
        return timedExecute("create_node_pc", () -> physicalArchitectureDelegator.createNodePC(diagramName, parentNodeName, name));
    }

    public String createBehaviourNodePC(String diagramName, String parentNodeName, String name) {
        return timedExecute("create_behaviour_node_pc", () -> physicalArchitectureDelegator.createBehaviourNodePC(diagramName, parentNodeName, name));
    }

    public String deployBehaviorPcToNodePc(String behaviorNodeName, String nodePcName) {
        return timedExecute("deploy_behavior_pc_to_node_pc", () -> physicalArchitectureDelegator.deployBehaviorPcToNodePc(behaviorNodeName, nodePcName));
    }

    public String createPhysicalFunction(String name) {
        return timedExecute("create_physical_function", () -> physicalArchitectureDelegator.createPhysicalFunction(name));
    }

    public String allocatePhysicalFunction(String functionName, String componentName) {
        return timedExecute("allocate_physical_function", () -> physicalArchitectureDelegator.allocatePhysicalFunction(functionName, componentName));
    }

    public String createAndAllocatePhysicalFunction(String functionName, String componentName) {
        return timedExecute("create_and_allocate_physical_function", () -> physicalArchitectureDelegator.createAndAllocatePhysicalFunction(functionName, componentName));
    }

    public String createPaHardwareModule(String diagramName, String nodeName, String behaviourName, String parentNodeName) {
        return timedExecute("create_pa_hardware_module", () -> physicalArchitectureDelegator.createPaHardwareModule(diagramName, nodeName, behaviourName, parentNodeName));
    }

    public String listPhysicalFunctions() {
        return timedExecute("list_physical_functions", () -> physicalArchitectureDelegator.listPhysicalFunctions());
    }

    public String listPhysicalComponents() {
        return timedExecute("list_physical_components", () -> physicalArchitectureDelegator.listPhysicalComponents());
    }

    // --- Interconnectivity ---
    public String createFunctionalExchange(String sourceFunctionName, String targetFunctionName, String exchangeName) {
        return timedExecute("create_functional_exchange", () -> interconnectivityDelegator.createFunctionalExchange(sourceFunctionName, targetFunctionName, exchangeName));
    }

    public String createComponentExchange(String sourceComponentName, String targetComponentName, String exchangeName) {
        return timedExecute("create_component_exchange", () -> interconnectivityDelegator.createComponentExchange(sourceComponentName, targetComponentName, exchangeName));
    }

    public String createPhysicalLink(String sourceNodeName, String targetNodeName, String linkName) {
        return timedExecute("create_physical_link", () -> interconnectivityDelegator.createPhysicalLink(sourceNodeName, targetNodeName, linkName));
    }

    public String allocateFunctionalExchangeToComponentExchange(String functionalExchangeName, String componentExchangeName) {
        return timedExecute("allocate_fx_to_cx", () -> interconnectivityDelegator.allocateFunctionalExchangeToComponentExchange(functionalExchangeName, componentExchangeName));
    }

    // --- Transitions ---
    public String transitionSystemFunctionToLogical(String systemFunctionName) {
        return timedExecute("transition_system_function", () -> transitionDelegator.transitionSystemFunctionToLogical(systemFunctionName));
    }

    public String transitionSystemActorToLogical(String actorName) {
        return timedExecute("transition_system_actor", () -> transitionDelegator.transitionSystemActorToLogical(actorName));
    }

    public String transitionEntireLayer(String direction) {
        return timedExecute("transition_entire_layer", () -> transitionDelegator.transitionEntireLayer(direction));
    }

    public String transitionLogicalActorToPhysical(String actorName) {
        return timedExecute("transition_logical_actor_to_physical", () -> transitionDelegator.transitionLogicalActorToPhysical(actorName));
    }

    // --- Diagrams ---
    public String refreshOpenDiagrams() {
        return timedExecute("refresh_diagrams", () -> diagramDelegator.refreshOpenDiagrams());
    }

    public String createLogicalArchitectureBlank(String diagramName) {
        return timedExecute("create_lab_blank", () -> diagramDelegator.createLogicalArchitectureBlank(diagramName));
    }

    public String createLabDiagram(String diagramName, String targetComponentNames) {
        return timedExecute("create_lab_diagram", () -> diagramDelegator.createLabDiagram(diagramName, targetComponentNames));
    }

    public String createSabDiagram(String diagramName, String targetComponentName) {
        return timedExecute("create_sab_diagram", () -> diagramDelegator.createSabDiagram(diagramName, targetComponentName));
    }

    public String createPabDiagram(String diagramName, String targetNodeNames) {
        return timedExecute("create_pab_diagram", () -> diagramDelegator.createPabDiagram(diagramName, targetNodeNames));
    }

    public String createDiagram(String diagramName, String viewpointName, String representationName) {
        return timedExecute("create_diagram", () -> diagramDelegator.createDiagram(diagramName, viewpointName, representationName));
    }

    public String refreshDiagram(String diagramName) {
        return timedExecute("refresh_diagram", () -> diagramDelegator.refreshDiagram(diagramName));
    }

    public String createPhysicalArchitectureBlank(String diagramName) {
        return timedExecute("create_pab_blank", () -> diagramDelegator.createPabDiagram(diagramName, ""));
    }

    // --- Traceability (validation hygiene) ---
    public String createCapability(String name) {
        return timedExecute("create_capability", () -> traceabilityDelegator.createCapability(name));
    }

    public String involveActorInCapability(String capabilityName, String actorName) {
        return timedExecute("involve_actor_in_capability", () -> traceabilityDelegator.involve_actor_in_capability(capabilityName, actorName));
    }

    public String setComponentExchangeKind(String exchangeName, String kindLiteral) {
        return timedExecute("set_component_exchange_kind", () -> traceabilityDelegator.set_component_exchange_kind(exchangeName, kindLiteral));
    }

    // --- High-level workflows ---
    public String setupSaLayer(String actors, String functions, String exchanges) {
        return timedExecute("setup_sa_layer", () -> systemEngineeringDelegator.setupSaLayer(actors, functions, exchanges));
    }

    public String validateModel() {
        return timedExecute("validate_model", () -> validationDelegator.validateModel());
    }
}
