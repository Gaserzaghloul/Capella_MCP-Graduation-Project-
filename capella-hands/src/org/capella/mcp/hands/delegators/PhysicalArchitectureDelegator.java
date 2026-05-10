package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.DiagramServices;
import org.capella.mcp.hands.utils.ExecutionHelper;
import org.capella.mcp.hands.utils.ModelHelper;
import org.capella.mcp.hands.utils.SessionHelper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.transaction.TransactionalEditingDomain;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.ui.PlatformUI;

/**
 * Handles all Physical Architecture (PA) layer operations.
 *
 * <p>A private {@link #runPaCommand} helper eliminates the session-guard /
 * transaction / save / refresh boilerplate that was previously copy-pasted
 * into every public method body.  Each public method now focuses purely on
 * the domain logic for its specific operation.</p>
 */
public class PhysicalArchitectureDelegator {

    // ── Internal functional interface ─────────────────────────────────────────

    /**
     * Encapsulates the domain work for a single PA operation.
     * Receives the already-resolved {@code PhysicalArchitecture} and the
     * {@code result[]} array to write the SUCCESS/ERROR string into.
     */
    @FunctionalInterface
    private interface PaOperation {
        void execute(org.polarsys.capella.core.data.pa.PhysicalArchitecture pa,
                     String[] result) throws Exception;
    }

    // ── Boilerplate-eliminating helper ────────────────────────────────────────

    /**
     * Runs {@code op} inside a properly guarded PA transaction:
     * <ol>
     *   <li>Resolves the active session.</li>
     *   <li>Wraps the work in {@link ExecutionHelper#runSafe}.</li>
     *   <li>Executes inside a named metrics-tracked EMF command.</li>
     *   <li>Saves and refreshes the workspace on success.</li>
     * </ol>
     *
     * @param session the already-validated active session
     * @param label   human-readable command label (for metrics)
     * @param op      the domain work to perform
     * @return SUCCESS/ERROR string
     */
    private String runPaCommand(Session session, String label, PaOperation op) {
        final String[] result = new String[1];
        ExecutionHelper.runSafe(() -> {
            try {
                TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                ExecutionHelper.executeWithMetrics(domain, label, () -> {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa =
                        ModelHelper.findPhysicalArchitecture(project);
                    if (pa == null) {
                        result[0] = "ERROR: Physical Architecture not found.";
                        return;
                    }
                    // Checked exception from PaOperation must be caught here because
                    // executeWithMetrics accepts a Runnable-like interface that does
                    // not declare 'throws Exception'.
                    try {
                        op.execute(pa, result);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                        result[0] = "ERROR: " + ex.getMessage();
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

    /** Guards the session and returns null when absent. */
    private Session requireSession() {
        Session s = SessionHelper.getActiveSession();
        return s; // callers check for null and return the error string
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** Creates a new Behaviour Physical Component with its representing Part. */
    public String createPhysicalComponent(final String name) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";
        return runPaCommand(session, "Create Physical Component", (pa, result) -> {
            org.polarsys.capella.core.data.pa.PhysicalComponent component =
                org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalComponent();
            component.setName(name);
            component.setNature(org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR);

            org.polarsys.capella.core.data.pa.PhysicalComponent mainPC = ModelHelper.getRootPhysicalComponent(pa);
            if (mainPC == null) {
                result[0] = "ERROR: Root Physical Component (Physical System) not found.";
                return;
            }
            mainPC.getOwnedPhysicalComponents().add(component);

            org.polarsys.capella.core.data.cs.Part part =
                org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE.createPart();
            part.setName(name);
            part.setAbstractType(component);
            mainPC.getOwnedFeatures().add(part);

            result[0] = "SUCCESS: Created Physical Component and Part '" + name + "'.";
        });
    }

    /** Creates a Physical Actor, optionally realizing a Logical Actor, and optionally visualising it. */
    public String createPhysicalActor(final String name,
                                      final String logicalActorName,
                                      final String diagramName) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";
        return runPaCommand(session, "Create Physical Actor", (pa, result) -> {
            org.polarsys.capella.core.data.la.LogicalArchitecture la =
                ModelHelper.findLogicalArchitecture(ModelHelper.findProject(session));

            org.polarsys.capella.core.data.pa.PhysicalComponent actor =
                org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalComponent();
            actor.setName(name);
            actor.setActor(true);
            actor.setNature(org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR);

            org.polarsys.capella.core.data.pa.PhysicalComponentPkg pkg =
                ModelHelper.getOrCreatePhysicalPkg(pa);
            pkg.getOwnedPhysicalComponents().add(actor);

            org.polarsys.capella.core.data.cs.Part part =
                org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE.createPart();
            part.setName(name);
            part.setAbstractType(actor);
            pkg.getOwnedParts().add(part);

            // ARCADIA traceability: PA Actor realises LA Actor
            if (isNonEmpty(logicalActorName) && la != null) {
                org.polarsys.capella.core.data.la.LogicalComponent laActor =
                    ModelHelper.findLogicalComponentByName(la, logicalActorName);
                if (laActor != null && laActor.isActor()) {
                    addToEListIfPresent(actor, "realizedLogicalActors", laActor);
                    addToEListIfPresent(actor, "realizedComponents", laActor);
                }
            }

            if (isNonEmpty(diagramName)) {
                DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
            }

            result[0] = "SUCCESS: Created Physical Actor '" + name + "'"
                    + (isNonEmpty(logicalActorName) ? " realizing Logical Actor '" + logicalActorName + "'" : "")
                    + (isNonEmpty(diagramName)      ? " and added to PAB '" + diagramName + "'"             : "")
                    + ".";
        });
    }

    /** Creates a Node PC (hardware board), optionally nested inside a parent Node. */
    public String createNodePC(final String diagramName,
                               final String parentNodeName,
                               final String name) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";
        return runPaCommand(session, "Create Node PC", (pa, result) -> {
            org.polarsys.capella.core.data.pa.PhysicalComponent component =
                org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalComponent();
            component.setName(name);
            component.setNature(org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE);

            org.polarsys.capella.core.data.cs.Part part =
                org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE.createPart();
            part.setAbstractType(component);
            part.setName(name);

            if (isNonEmpty(parentNodeName)) {
                org.polarsys.capella.core.data.pa.PhysicalComponent parentNode =
                    ModelHelper.findPhysicalComponentByName(pa, parentNodeName);
                if (parentNode == null) {
                    result[0] = "ERROR: Parent PC '" + parentNodeName + "' not found.";
                    return;
                }
                parentNode.getOwnedPhysicalComponents().add(component);
                parentNode.getOwnedFeatures().add(part);
                result[0] = "SUCCESS: Created Node PC '" + name
                        + "' inside '" + parentNodeName
                        + "' on diagram '" + diagramName + "'.";
            } else {
                org.polarsys.capella.core.data.pa.PhysicalComponent mainPC = ModelHelper.getRootPhysicalComponent(pa);
                if (mainPC == null) {
                    result[0] = "ERROR: Root Physical Component (Physical System) not found.";
                    return;
                }
                mainPC.getOwnedPhysicalComponents().add(component);
                mainPC.getOwnedFeatures().add(part);
                result[0] = "SUCCESS: Created Node PC '" + name
                        + "' at root level on diagram '" + diagramName + "'.";
            }

            DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
        });
    }

    /** Creates a Behaviour PC nested inside an existing Node PC. */
    public String createBehaviourNodePC(final String diagramName,
                                        final String parentNodeName,
                                        final String name) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";
        return runPaCommand(session, "Create Behavior Node PC", (pa, result) -> {
            org.polarsys.capella.core.data.pa.PhysicalComponent parentNode =
                ModelHelper.findPhysicalComponentByName(pa, parentNodeName);
            if (parentNode == null) {
                result[0] = "ERROR: Parent Node PC '" + parentNodeName + "' not found.";
                return;
            }

            org.polarsys.capella.core.data.pa.PhysicalComponent component =
                org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalComponent();
            component.setName(name);
            component.setNature(org.polarsys.capella.core.data.pa.PhysicalComponentNature.BEHAVIOR);
            parentNode.getOwnedPhysicalComponents().add(component);

            org.polarsys.capella.core.data.cs.Part part =
                org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE.createPart();
            part.setAbstractType(component);
            part.setName(name);
            parentNode.getOwnedFeatures().add(part);

            // Create view on diagram — prefer PAB_Deployment mapping inside parent
            org.eclipse.sirius.diagram.DDiagramElement de = null;
            if (!parentNode.getRepresentingParts().isEmpty()) {
                org.polarsys.capella.core.data.cs.Part parentPart = parentNode.getRepresentingParts().get(0);
                de = DiagramServices.createContainerNested(session, diagramName, parentPart, part, "PAB_Deployment");
                if (de == null) {
                    de = DiagramServices.createContainerNested(session, diagramName, parentPart, part, "PAB_PC");
                }
            }
            if (de == null) {
                DiagramServices.createContainer(session, diagramName, part, "PAB_PC");
            }

            result[0] = "SUCCESS: Created Behaviour Node PC '" + name
                    + "' inside '" + parentNodeName
                    + "' and added to diagram '" + diagramName + "'.";
        });
    }

    /** Deploys a Behaviour PC onto a Node PC via a PartDeploymentLink. */
    public String deployBehaviorPcToNodePc(final String behaviorPcName, final String nodePcName) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";

        // deployBehaviorPcToNodePc needs syncExec because it interacts with the
        // display thread for diagram realignment (matches original implementation).
        final String[] result = new String[1];
        PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
            try {
                TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                ExecutionHelper.executeWithMetrics(domain, "Deploy Behavior PC", () -> {
                    org.polarsys.capella.core.data.capellamodeller.Project project =
                        ModelHelper.findProject(session);
                    org.polarsys.capella.core.data.pa.PhysicalArchitecture pa =
                        ModelHelper.findPhysicalArchitecture(project);
                    if (pa == null) { result[0] = "ERROR: Physical Architecture not found."; return; }

                    org.polarsys.capella.core.data.pa.PhysicalComponent behaviorPc =
                        ModelHelper.findBehaviorPhysicalComponentByName(pa, behaviorPcName);
                    org.polarsys.capella.core.data.pa.PhysicalComponent nodePc =
                        ModelHelper.findNodePhysicalComponentByName(pa, nodePcName);

                    if (behaviorPc == null) behaviorPc = ModelHelper.findPhysicalComponentByName(pa, behaviorPcName);
                    if (behaviorPc == null) { result[0] = "ERROR: Behavior PC '" + behaviorPcName + "' not found."; return; }
                    if (nodePc    == null) { result[0] = "ERROR: Node PC '"     + nodePcName    + "' not found."; return; }

                    org.polarsys.capella.core.data.cs.Part behaviorPart = getOrCreatePart(behaviorPc, behaviorPcName);
                    org.polarsys.capella.core.data.cs.Part nodePart     = getOrCreatePart(nodePc,     nodePcName);

                    org.polarsys.capella.core.data.pa.deployment.PartDeploymentLink deployment =
                        org.polarsys.capella.core.data.pa.deployment.DeploymentFactory.eINSTANCE
                            .createPartDeploymentLink();
                    deployment.setDeployedElement(behaviorPart);
                    deployment.setLocation(nodePart);
                    pa.getOwnedDeployments().add(deployment);

                    result[0] = "SUCCESS: Deployed Behavior PC '" + behaviorPcName
                            + "' onto Node PC '" + nodePcName + "'.";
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

    /** Creates a new Physical Function under the root Physical Function. */
    public String createPhysicalFunction(final String name) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";
        return runPaCommand(session, "Create Physical Function", (pa, result) -> {
            org.polarsys.capella.core.data.pa.PhysicalFunction function =
                org.polarsys.capella.core.data.pa.PaFactory.eINSTANCE.createPhysicalFunction();
            function.setName(name);
            ModelHelper.getRootPhysicalFunction(pa).getOwnedFunctions().add(function);
            result[0] = "SUCCESS: Created Physical Function '" + name + "'.";
        });
    }

    /** Allocates a Physical Function to a Physical Component. */
    public String allocatePhysicalFunction(final String functionName, final String componentName) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";
        return runPaCommand(session, "Allocate Physical Function", (pa, result) -> {
            org.polarsys.capella.core.data.pa.PhysicalFunction pf =
                ModelHelper.findPhysicalFunctionByName(pa, functionName);
            org.polarsys.capella.core.data.pa.PhysicalComponent pc =
                ModelHelper.findPhysicalComponentByName(pa, componentName);

            if (pf == null) { result[0] = "ERROR: Physical Function '" + functionName + "' not found."; return; }
            if (pc == null) { result[0] = "ERROR: Physical Component '" + componentName + "' not found."; return; }

            org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc =
                org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE.createComponentFunctionalAllocation();
            alloc.setTargetElement(pf);
            alloc.setSourceElement(pc);
            pc.getOwnedFunctionalAllocation().add(alloc);

            result[0] = "SUCCESS: Allocated Physical Function '" + functionName
                    + "' to Physical Component '" + componentName + "'.";
        });
    }

    /** Lists all Physical Functions with their allocation info. */
    public String listPhysicalFunctions() {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";

        final String[] result = new String[1];
        ExecutionHelper.runSafe(() -> {
            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper.findPhysicalArchitecture(project);
            if (pa == null) { result[0] = "ERROR: Physical Architecture not found."; return; }

            StringBuilder sb = new StringBuilder("Physical Functions:\n");
            int count = 0;
            org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
            while (it.hasNext()) {
                EObject obj = it.next();
                if (!(obj instanceof org.polarsys.capella.core.data.pa.PhysicalFunction)) continue;
                org.polarsys.capella.core.data.pa.PhysicalFunction pf =
                    (org.polarsys.capella.core.data.pa.PhysicalFunction) obj;
                sb.append("  - ").append(pf.getName());
                for (org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation a :
                        pf.getComponentFunctionalAllocations()) {
                    if (a.getSourceElement() != null) {
                        sb.append(" [allocated to: ").append(getNameFeature(a.getSourceElement())).append("]");
                    }
                }
                sb.append("\n");
                count++;
            }
            sb.append("Total: ").append(count);
            result[0] = sb.toString();
        });
        return result[0];
    }

    /** Lists all Physical Components (Node and Behaviour) with hierarchy info. */
    public String listPhysicalComponents() {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";

        final String[] result = new String[1];
        ExecutionHelper.runSafe(() -> {
            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
            org.polarsys.capella.core.data.pa.PhysicalArchitecture pa = ModelHelper.findPhysicalArchitecture(project);
            if (pa == null) { result[0] = "ERROR: Physical Architecture not found."; return; }

            StringBuilder sb = new StringBuilder("Physical Components:\n");
            int count = 0;
            org.eclipse.emf.common.util.TreeIterator<EObject> it = pa.eAllContents();
            while (it.hasNext()) {
                EObject obj = it.next();
                if (!(obj instanceof org.polarsys.capella.core.data.pa.PhysicalComponent)) continue;
                org.polarsys.capella.core.data.pa.PhysicalComponent pc =
                    (org.polarsys.capella.core.data.pa.PhysicalComponent) obj;
                String nature = (pc.getNature() == org.polarsys.capella.core.data.pa.PhysicalComponentNature.NODE)
                        ? "NODE" : "BEHAVIOR";
                sb.append("  - [").append(nature).append("] ").append(pc.getName());
                if (pc.eContainer() instanceof org.polarsys.capella.core.data.pa.PhysicalComponent) {
                    sb.append(" (inside: ")
                      .append(((org.polarsys.capella.core.data.pa.PhysicalComponent) pc.eContainer()).getName())
                      .append(")");
                }
                sb.append("\n");
                count++;
            }
            sb.append("Total: ").append(count);
            result[0] = sb.toString();
        });
        return result[0];
    }

    // ── Merged/composite operations ───────────────────────────────────────────

    /**
     * Creates a Physical Function AND allocates it to a component in a single
     * batch — saves one round-trip compared to calling both operations separately.
     */
    public String createAndAllocatePhysicalFunction(final String functionName, final String componentName) {
        ExecutionHelper.beginBatch();
        try {
            String r1 = createPhysicalFunction(functionName);
            if (r1.startsWith("ERROR")) return r1;
            String r2 = allocatePhysicalFunction(functionName, componentName);
            return r1 + "\n" + r2;
        } finally {
            ExecutionHelper.endBatch();
        }
    }

    /**
     * High-level workflow: creates a Node PC and deploys an existing Behaviour PC
     * onto it. Assumes the Behaviour PC is already a sibling at root level (e.g.
     * from {@code transition_entire_layer}).
     *
     * @param diagramName    PAB diagram to visualise on
     * @param nodeName       Name of the new Node PC (hardware board)
     * @param behaviourName  Name of the existing Behaviour PC (software module)
     * @param parentNodeName Optional parent Node PC (empty = root)
     */
    public String createPaHardwareModule(final String diagramName,
                                         final String nodeName,
                                         final String behaviourName,
                                         final String parentNodeName) {
        ExecutionHelper.beginBatch();
        StringBuilder report = new StringBuilder();
        int errors = 0;
        try {
            String r = createNodePC(diagramName, parentNodeName != null ? parentNodeName : "", nodeName);
            report.append(r).append("\n");
            if (r.startsWith("ERROR")) errors++;

            if (isNonEmpty(behaviourName) && errors == 0) {
                r = deployBehaviorPcToNodePc(behaviourName, nodeName);
                report.append(r).append("\n");
                if (r.startsWith("ERROR")) errors++;
            }
        } finally {
            String batchResult = ExecutionHelper.endBatch(false);
            report.append(batchResult).append("\n");
        }
        report.insert(0, (errors == 0 ? "SUCCESS" : "PARTIAL (" + errors + " error(s))")
                + ": PA hardware module created.\n");
        return report.toString();
    }

    /** Realizes a Logical Component into a Physical Component. */
    public String realizeLogicalComponent(final String pcName, final String lcName) {
        Session session = requireSession();
        if (session == null) return "ERROR: No active session.";
        return runPaCommand(session, "Realize Logical Component", (pa, result) -> {
            org.polarsys.capella.core.data.pa.PhysicalComponent pc =
                ModelHelper.findPhysicalComponentByName(pa, pcName);
            org.polarsys.capella.core.data.la.LogicalArchitecture la =
                ModelHelper.findLogicalArchitecture(ModelHelper.findProject(session));
            if (pc == null) { result[0] = "ERROR: Physical Component '" + pcName + "' not found."; return; }
            if (la == null) { result[0] = "ERROR: Logical Architecture not found."; return; }
            
            org.polarsys.capella.core.data.la.LogicalComponent lc =
                ModelHelper.findLogicalComponentByName(la, lcName);
            if (lc == null) { result[0] = "ERROR: Logical Component '" + lcName + "' not found."; return; }

            addToEListIfPresent(pc, "realizedComponents", lc);
            result[0] = "SUCCESS: Physical Component '" + pcName + "' realizes Logical Component '" + lcName + "'.";
        });
    }

    // ── Private utilities ─────────────────────────────────────────────────────

    /** Finds or creates the representing Part for a Physical Component. */
    private org.polarsys.capella.core.data.cs.Part getOrCreatePart(
            org.polarsys.capella.core.data.pa.PhysicalComponent pc, String name) {
        if (!pc.getRepresentingParts().isEmpty()) return pc.getRepresentingParts().get(0);
        org.polarsys.capella.core.data.cs.Part part =
            org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE.createPart();
        part.setName(name);
        part.setAbstractType(pc);
        pc.getOwnedFeatures().add(part);
        return part;
    }

    /** Returns true when {@code s} is non-null and non-blank. */
    private static boolean isNonEmpty(String s) {
        return s != null && !s.trim().isEmpty();
    }

    /** Reads the "name" structural feature from an EObject safely. */
    private static String getNameFeature(EObject obj) {
        try {
            org.eclipse.emf.ecore.EStructuralFeature f = obj.eClass().getEStructuralFeature("name");
            if (f != null) return String.valueOf(obj.eGet(f));
        } catch (Exception ignored) { }
        return "unknown";
    }

    /** Reflectively adds {@code value} to the named EList feature on {@code owner}. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean addToEListIfPresent(EObject owner, String featureName, EObject value) {
        if (owner == null || value == null) return false;
        org.eclipse.emf.ecore.EStructuralFeature f = owner.eClass().getEStructuralFeature(featureName);
        if (f == null) return false;
        try {
            Object cur = owner.eGet(f);
            if (cur instanceof org.eclipse.emf.common.util.EList) {
                ((org.eclipse.emf.common.util.EList) cur).add(value);
                return true;
            }
        } catch (Exception ignored) { }
        return false;
    }
}
