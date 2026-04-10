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

    // ── BATCH MODE ────────────────────────────────────────────────────────────
    /**
     * Begins a batch operation. All session.save() and refreshWorkspace() calls
     * inside delegators are suppressed until endBatch() is called.
     * MUST be paired with a matching endBatch() call.
     */
    public String beginBatch() {
        ExecutionHelper.beginBatch();
        return "BATCH_BEGIN: save/refresh deferred until end_batch.";
    }

    /**
     * Ends a batch operation: flushes exactly one session.save() + one
     * refreshWorkspace() accumulated during the batch.
     * Nested-batch safe: if a merged tool (e.g. createAndAllocatePhysicalFunction)
     * internally called beginBatch/endBatch, those inner calls do NOT flush early.
     */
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

    /**
     * Executes an array of methods mapped dynamically by the MCP Server in one Py4J transmission.
     */
    @SuppressWarnings("rawtypes")
    public String executeBatchCalls(java.util.List methodNames, java.util.List allArgs, boolean skipRefresh) {
        StringBuilder errorSummary = new StringBuilder();
        StringBuilder timingSummary = new StringBuilder();
        int success = 0;
        int error = 0;
        boolean batchFailed = false;
        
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
                
                long start = System.nanoTime();
                try {
                    java.lang.reflect.Method m = getCachedMethod(methodName, argTypes);
                    Object res = m.invoke(this, invokeArgs);
                    long durationMs = (System.nanoTime() - start) / 1_000_000;
                    
                    String resStr = res != null ? res.toString() : "";
                    if (resStr.startsWith("ERROR") || resStr.startsWith("FATAL")) {
                        error++;
                        batchFailed = true;
                        errorSummary.append("\n[ERROR] ").append(methodName).append(" (").append(durationMs).append("ms): ").append(resStr);
                    } else {
                        success++;
                        timingSummary.append("\n[SUCCESS] ").append(methodName).append(" => ").append(durationMs).append("ms");
                    }
                } catch (Exception e) {
                    long durationMs = (System.nanoTime() - start) / 1_000_000;
                    error++;
                    batchFailed = true;
                    errorSummary.append("\n[FATAL] ").append(methodName).append(" (").append(durationMs).append("ms): ")
                           .append(e.getCause() != null ? e.getCause().getMessage() : e.getMessage());
                }
            }
            int total = success + error;
            String status = batchFailed ? "PARTIAL_FAILURE (Soft Transaction Log)" : "SUCCESS (Complete)";
            return "\nSTATUS: " + status + "\nExecuted: " + total + " / " + methodNames.size() + "\nSucceeded: " + success + "\nFailed: " + error + "\nTiming Logs:" + timingSummary.toString() + "\nErrors:" + errorSummary.toString();
        } finally {
            ExecutionHelper.endBatch(skipRefresh);
        }
    }

    /**
     * Emergency: forcibly exits ALL batch levels and flushes save+refresh.
     * Use only if begin_batch was called but end_batch was never reached
     * (e.g. after an error mid-workflow).
     */
    public String forceEndBatch() {
        return ExecutionHelper.forceEndBatch();
    }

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

    /** MERGED TOOL: create + allocate in one round-trip. */
    public String createAndAllocatePhysicalFunction(String functionName, String componentName) {
        return physicalArchitectureDelegator.createAndAllocatePhysicalFunction(functionName, componentName);
    }

    /** WORKFLOW TOOL: create Node PC + deploy Behaviour PC — 2 operations in 1 round-trip. */
    public String createPaHardwareModule(String diagramName, String nodeName,
            String behaviourName, String parentNodeName) {
        return physicalArchitectureDelegator.createPaHardwareModule(
                diagramName, nodeName, behaviourName, parentNodeName);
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

    // ── HIGH-LEVEL WORKFLOW TOOLS ──────────────────────────────────────────────
    /**
     * Sets up the entire System Analysis layer in a single round-trip.
     * actors:    CSV of actor names
     * functions: CSV of "functionName:actorName" pairs
     * exchanges: CSV of "srcFn>tgtFn:exchangeName" (exchanges are noted for manual follow-up)
     * diagramName: optional SAB diagram name
     */
    public String setupSaLayer(String actors, String functions,
            String exchanges) {
        return systemEngineeringDelegator.setupSaLayer(actors, functions, exchanges);
    }
}
