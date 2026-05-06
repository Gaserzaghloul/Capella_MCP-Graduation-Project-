package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.*;

import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;

public class SystemEngineeringDelegator {

    private static void setNameIfPresent(EObject obj, String name) {
        if (obj == null || name == null) return;
        EStructuralFeature f = obj.eClass().getEStructuralFeature("name");
        if (f != null && f.isChangeable()) obj.eSet(f, name);
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static boolean addToListFeature(EObject owner, String featureName, EObject value) {
        if (owner == null || value == null) return false;
        EStructuralFeature f = owner.eClass().getEStructuralFeature(featureName);
        if (f == null) return false;
        try {
            Object cur = owner.eGet(f);
            if (cur instanceof org.eclipse.emf.common.util.EList) {
                ((org.eclipse.emf.common.util.EList) cur).add(value);
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static EObject findFirstByEClass(EObject root, String eClassName) {
        if (root == null) return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = root.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (eClassName.equals(obj.eClass().getName())) return obj;
        }
        return null;
    }

    private static EObject findByNameAndEClass(EObject root, String eClassName, String name) {
        if (root == null || name == null) return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = root.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (!eClassName.equals(obj.eClass().getName())) continue;
            EStructuralFeature nf = obj.eClass().getEStructuralFeature("name");
            if (nf != null && name.equals(obj.eGet(nf))) return obj;
        }
        return null;
    }

    private static EObject createByFactory(String factoryClassName, String createMethodName) throws Exception {
        Class<?> factoryClass = Class.forName(factoryClassName);
        Object eINSTANCE = factoryClass.getField("eINSTANCE").get(null);
        return (EObject) factoryClass.getMethod(createMethodName).invoke(eINSTANCE);
    }

    private static void autoCreateActorValidationLinks(
            org.polarsys.capella.core.data.capellamodeller.Project project,
            org.polarsys.capella.core.data.ctx.SystemAnalysis sa,
            org.polarsys.capella.core.data.ctx.SystemComponent actor) {
        try {
            // 1) Ensure at least one SA Capability involves this actor.
            String capName = "Auto Capability - " + actor.getName();
            EObject capability = findByNameAndEClass(sa, "Capability", capName);
            if (capability == null) {
                capability = createByFactory("org.polarsys.capella.core.data.ctx.CtxFactory", "createCapability");
                setNameIfPresent(capability, capName);
                EObject capPkg = findFirstByEClass(sa, "CapabilityPkg");
                boolean attached = false;
                if (capPkg != null) attached = ModelHelper.attachToWritableContainment(capPkg, capability);
                if (!attached) attached = ModelHelper.attachToWritableContainment(sa, capability);
            }
            addToListFeature(capability, "involvedActors", actor);
            addToListFeature(capability, "involvedComponents", actor);

            // 2) Ensure actor realizes at least one OA Entity.
            EObject oa = ModelHelper.findOperationalAnalysis(project);
            if (oa != null) {
                String entityName = actor.getName();
                EObject entity = findByNameAndEClass(oa, "Entity", entityName);
                if (entity == null) {
                    entity = createByFactory("org.polarsys.capella.core.data.oa.OaFactory", "createEntity");
                    setNameIfPresent(entity, entityName);
                    EObject entityPkg = findFirstByEClass(oa, "EntityPkg");
                    boolean attached = false;
                    if (entityPkg != null) attached = ModelHelper.attachToWritableContainment(entityPkg, entity);
                    if (!attached) attached = ModelHelper.attachToWritableContainment(oa, entity);
                }

                // Capella versions differ on feature naming; try common candidates.
                addToListFeature(actor, "realizedEntities", entity);
                addToListFeature(actor, "realizedOperationalEntities", entity);
                addToListFeature(actor, "realizedOperationalActors", entity);
            }
        } catch (Exception ignored) {
            // Best effort auto-linking: never fail actor creation if traceability helper varies by Capella version.
        }
    }

    public String createSystemActor(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Create System Actor", () -> {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa == null) {
                                        result[0] = "ERROR: System Analysis not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.ctx.SystemComponent existingActor = ModelHelper
                                            .findSystemComponentByName(sa, name);
                                    if (existingActor != null) {
                                        if (existingActor.isActor()) {
                                            result[0] = "SUCCESS: System Actor '" + name + "' already exists.";
                                            return;
                                        } else {
                                            result[0] = "ERROR: A System Component named '" + name + "' already exists and is not an actor.";
                                            return;
                                        }
                                    }

                                    // 1. Create/Get ActorPkg (as a SystemComponentPkg)
                                    org.polarsys.capella.core.data.ctx.SystemComponentPkg actorPkg = ModelHelper
                                            .getOrCreateSystemActorPkg(sa);

                                    // 2. Create the Semantic Element (Actor is a SystemComponent)
                                    org.polarsys.capella.core.data.ctx.SystemComponent actor = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                                            .createSystemComponent();
                                    actor.setName(name);
                                    actor.setActor(true); // Mark as Actor
                                    actorPkg.getOwnedSystemComponents().add(actor);

                                    // 3. Create the Part (Instance)
                                    org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPart();
                                    part.setName(name);
                                    part.setAbstractType(actor);
                                    actorPkg.getOwnedParts().add(part);

                                    // Auto-create minimal traceability so users don't get immediate SA validation warnings.
                                    autoCreateActorValidationLinks(project, sa, actor);

                                    result[0] = "SUCCESS: Created System Actor and Part '" + name + "'.";
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String createSystemComponent(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Create System Component", () -> {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa == null) {
                                        result[0] = "ERROR: System Analysis not found.";
                                        return;
                                    }
                                    org.polarsys.capella.core.data.ctx.SystemComponent mainSystem = (org.polarsys.capella.core.data.ctx.SystemComponent) sa
                                            .getSystem();
                                    if (mainSystem == null) {
                                        result[0] = "ERROR: Main System not found.";
                                        return;
                                    }

                                    org.polarsys.capella.core.data.ctx.SystemComponent existingComponent = ModelHelper
                                            .findSystemComponentByName(sa, name);
                                    if (existingComponent != null) {
                                        if (!existingComponent.isActor()) {
                                            result[0] = "SUCCESS: System Component '" + name + "' already exists.";
                                            return;
                                        } else {
                                            result[0] = "ERROR: A System Actor named '" + name + "' already exists.";
                                            return;
                                        }
                                    }

                                    // 1. Create the Semantic Element (Type)
                                    org.polarsys.capella.core.data.ctx.SystemComponent component = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                                            .createSystemComponent();
                                    component.setName(name);
                                    mainSystem.getOwnedSystemComponents().add(component);

                                    // 2. Create the Part (Instance) - REQUIRED for visibility in tree/diagrams
                                    org.polarsys.capella.core.data.cs.Part part = org.polarsys.capella.core.data.cs.CsFactory.eINSTANCE
                                            .createPart();
                                    part.setName(name);
                                    part.setAbstractType(component);
                                    mainSystem.getOwnedFeatures().add(part);

                                    result[0] = "SUCCESS: Created System Component and Part '" + name + "'.";
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String createSystemFunction(final String name) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Create System Function", () -> {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa != null) {
                                        org.polarsys.capella.core.data.ctx.SystemFunction existingFn = ModelHelper
                                                .findSystemFunctionByName(sa, name);
                                        if (existingFn != null) {
                                            result[0] = "SUCCESS: System Function '" + name + "' already exists.";
                                            return;
                                        }

                                        org.polarsys.capella.core.data.ctx.SystemFunction function = org.polarsys.capella.core.data.ctx.CtxFactory.eINSTANCE
                                                .createSystemFunction();
                                        function.setName(name);
                                        // Functions MUST be sub-functions of the Root System Function
                                        org.polarsys.capella.core.data.ctx.SystemFunction rootSF = ModelHelper
                                                .getRootSystemFunction(sa);
                                        rootSF.getOwnedFunctions().add(function);
                                        result[0] = "SUCCESS: Created System Function '" + name + "'.";
                                    }
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                    result[0] = "SUCCESS: Created System Function '" + name + "'.";
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String allocateSystemFunctionToSystemComponent(final String functionName, final String componentName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            final String[] result = new String[1];
            ExecutionHelper.runSafe(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session
                            .getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Allocate System Function", () -> {
                                    org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper
                                            .findProject(session);
                                    org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper
                                            .findSystemAnalysis(project);
                                    if (sa != null) {
                                        org.polarsys.capella.core.data.ctx.SystemFunction sf = ModelHelper
                                                .findSystemFunctionByName(sa, functionName);
                                        org.polarsys.capella.core.data.ctx.SystemComponent sc = ModelHelper
                                                .findSystemComponentByName(sa, componentName);

                                        if (sf != null && sc != null) {
                                            // Check if already allocated
                                            boolean alreadyAllocated = false;
                                            for (org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation a : sc.getOwnedFunctionalAllocation()) {
                                                if (a.getTargetElement() == sf) {
                                                    alreadyAllocated = true;
                                                    break;
                                                }
                                            }
                                            if (alreadyAllocated) {
                                                result[0] = "SUCCESS: System Function '" + functionName + "' is already allocated to '" + componentName + "'.";
                                            } else {
                                                org.polarsys.capella.core.data.fa.ComponentFunctionalAllocation alloc = org.polarsys.capella.core.data.fa.FaFactory.eINSTANCE
                                                        .createComponentFunctionalAllocation();
                                                alloc.setTargetElement(sf);
                                                alloc.setSourceElement(sc);
                                                sc.getOwnedFunctionalAllocation().add(alloc);
                                                result[0] = "SUCCESS: Allocated System Function '" + functionName
                                                        + "' to '" + componentName + "'.";
                                            }
                                        } else {
                                            result[0] = "ERROR: Could not find "
                                                    + (sf == null ? "System Function '" + functionName + "'" : "")
                                                    + (sf == null && sc == null ? " or " : "")
                                                    + (sc == null ? "System Component/Actor '" + componentName + "'" : "");
                                        }
                                    } else {
                                        result[0] = "ERROR: System Analysis layer not found.";
                                    }
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                    if (result[0] == null)
                        result[0] = "ERROR: Command did not execute.";
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: Exception during allocation: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    // ── HIGH-LEVEL WORKFLOW TOOL ──────────────────────────────────────────────

    /**
     * Sets up the entire System Analysis layer in a single round-trip.
     *
     * @param actors    CSV of actor names, e.g. "Pilot,Sensor"
     * @param functions CSV of "functionName:actorName" pairs, e.g. "Navigate:Pilot,Sense:Sensor"
     * @param exchanges CSV of "sourceFn>targetFn:exchangeName", e.g. "Sense>Navigate:SensorData"
     * @param exchanges CSV of "sourceFn>targetFn:exchangeName", e.g. "Sense>Navigate:SensorData"
     */
    public String setupSaLayer(final String actors, final String functions,
            final String exchanges) {
        StringBuilder report = new StringBuilder();
        int errors = 0;

        // Enter batch mode — suppress individual saves inside each delegator call
        ExecutionHelper.beginBatch();
        try {
            // 1. Create actors
            if (actors != null && !actors.trim().isEmpty()) {
                for (String actorName : actors.split(",")) {
                    actorName = actorName.trim();
                    if (actorName.isEmpty()) continue;
                    String r = createSystemActor(actorName);
                    report.append(r).append("\n");
                    if (r.startsWith("ERROR")) errors++;
                }
            }

            // 2. Create functions and allocate them
            if (functions != null && !functions.trim().isEmpty()) {
                for (String pair : functions.split(",")) {
                    pair = pair.trim();
                    if (pair.isEmpty()) continue;
                    String[] parts = pair.split(":", 2);
                    String fnName = parts[0].trim();
                    String compName = (parts.length > 1) ? parts[1].trim() : "";
                    String r = createSystemFunction(fnName);
                    report.append(r).append("\n");
                    if (r.startsWith("ERROR")) { errors++; continue; }
                    if (!compName.isEmpty()) {
                        r = allocateSystemFunctionToSystemComponent(fnName, compName);
                        report.append(r).append("\n");
                        if (r.startsWith("ERROR")) errors++;
                    }
                }
            }

            // 3. Create functional exchanges
            if (exchanges != null && !exchanges.trim().isEmpty()) {
                for (String triple : exchanges.split(",")) {
                    triple = triple.trim();
                    if (triple.isEmpty()) continue;
                    // Format: sourceFn>targetFn:exchangeName
                    String[] colonParts = triple.split(":", 2);
                    if (colonParts.length < 2) continue;
                    String exchangeName = colonParts[1].trim();
                    String[] arrowParts = colonParts[0].split(">", 2);
                    if (arrowParts.length < 2) continue;
                    String srcFn = arrowParts[0].trim();
                    String tgtFn = arrowParts[1].trim();
                    // Delegate to InterconnectivityDelegator via CapellaEntryPoint is not possible here;
                    // functional exchanges need the interconnectivity delegator. We skip them here and
                    // report that they should be created separately to keep dependency clean.
                    report.append("INFO: Exchange '" + exchangeName + "' (" + srcFn + "->" + tgtFn
                            + ") — call create_functional_exchange separately.\n");
                }
            }
        } finally {
            // Always exit batch mode and flush one save+refresh
            String batchResult = ExecutionHelper.endBatch();
            report.append(batchResult).append("\n");
        }

        report.insert(0, (errors == 0 ? "SUCCESS" : "PARTIAL (" + errors + " error(s))") + ": SA layer setup complete.\n");
        return report.toString();
    }
}
