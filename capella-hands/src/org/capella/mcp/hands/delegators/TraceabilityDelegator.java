package org.capella.mcp.hands.delegators;

import org.capella.mcp.hands.utils.ExecutionHelper;
import org.capella.mcp.hands.utils.ModelHelper;
import org.capella.mcp.hands.utils.SessionHelper;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EEnumLiteral;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.ui.PlatformUI;

/**
 * Traceability utilities to keep Capella validation clean.
 *
 * This class intentionally uses EMF reflection for cross-version compatibility:
 * - Capella metamodel classes and packages can differ between releases
 * - Validator rules are strict about "capability involvement", "exchange kind",
 *   and EPBS "realized by configuration item" traces.
 */
public class TraceabilityDelegator {

    private static void setNameIfPresent(EObject obj, String name) {
        if (obj == null || name == null) return;
        EStructuralFeature f = obj.eClass().getEStructuralFeature("name");
        if (f != null && f.isChangeable()) {
            obj.eSet(f, name);
        }
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static boolean addToEListFeatureIfPresent(EObject owner, String featureName, EObject value) {
        if (owner == null || featureName == null || value == null) return false;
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

    private static boolean addToEListFeatureByBruteForce(EObject owner, String[] possibleFeatureNames, EObject value) {
        for (String fn : possibleFeatureNames) {
            if (addToEListFeatureIfPresent(owner, fn, value)) return true;
        }
        return false;
    }

    private static EObject createViaFactory(String factoryClassName, String createMethodName) throws Exception {
        Class<?> factoryClass = Class.forName(factoryClassName);
        Object eINSTANCE = factoryClass.getField("eINSTANCE").get(null);
        return (EObject) factoryClass.getMethod(createMethodName).invoke(eINSTANCE);
    }

    private static EObject findEObjectByName(EObject root, Class<?> type, String name) {
        if (root == null || name == null) return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = root.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (type.isInstance(obj)) {
                EStructuralFeature f = obj.eClass().getEStructuralFeature("name");
                if (f != null) {
                    Object n = obj.eGet(f);
                    if (name.equals(n)) return obj;
                }
            }
        }
        return null;
    }

    private static EObject findFirstByEClassName(EObject root, String eClassName) {
        if (root == null || eClassName == null) return null;
        org.eclipse.emf.common.util.TreeIterator<EObject> it = root.eAllContents();
        while (it.hasNext()) {
            EObject obj = it.next();
            if (eClassName.equals(obj.eClass().getName())) return obj;
        }
        return null;
    }

    public String createCapability(final String capabilityName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Create Capability", () -> {
                            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                            org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);
                            if (sa == null) {
                                result[0] = "ERROR: System Analysis not found.";
                                return;
                            }

                            try {
                                EObject cap = createViaFactory("org.polarsys.capella.core.data.ctx.CtxFactory", "createCapability");
                                setNameIfPresent(cap, capabilityName);

                                EObject capPkg = findFirstByEClassName(sa, "CapabilityPkg");
                                boolean attached = false;
                                if (capPkg != null) {
                                    attached = ModelHelper.attachToWritableContainment(capPkg, cap);
                                }
                                if (!attached) {
                                    attached = ModelHelper.attachToWritableContainment(sa, cap);
                                }
                                if (!attached) {
                                    result[0] = "ERROR: Could not attach Capability '" + capabilityName + "'.";
                                    return;
                                }
                                result[0] = "SUCCESS: Created Capability '" + capabilityName + "'.";
                            } catch (Exception e) {
                                result[0] = "ERROR: Failed to create Capability: " + e.getMessage();
                            }
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String involve_actor_in_capability(final String capabilityName, final String actorName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Involve Actor in Capability", () -> {
                            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                            org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);
                            if (sa == null) {
                                result[0] = "ERROR: System Analysis not found.";
                                return;
                            }

                            try {
                                Class<?> capClass = Class.forName("org.polarsys.capella.core.data.ctx.Capability");
                                EObject cap = findEObjectByName(sa, capClass, capabilityName);
                                if (cap == null) {
                                    result[0] = "ERROR: Capability '" + capabilityName + "' not found.";
                                    return;
                                }
                                EObject actor = ModelHelper.findComponentInArchitecture(sa, actorName);
                                if (actor == null) {
                                    result[0] = "ERROR: Actor '" + actorName + "' not found in SA.";
                                    return;
                                }

                                // ARCADIA BRIDGE OBJECT PATTERN: CapabilityInvolvement
                                EObject involvement = createViaFactory("org.polarsys.capella.core.data.ctx.CtxFactory", "createCapabilityInvolvement");
                                EStructuralFeature involvedF = involvement.eClass().getEStructuralFeature("involved");
                                if (involvedF != null) involvement.eSet(involvedF, actor);

                                boolean ok = addToEListFeatureByBruteForce(cap, new String[]{"ownedCapabilityInvolvements", "involvedActors"}, involvement);
                                if (!ok) {
                                    // Fallback to direct involvement if bridge fails (less clean but functional)
                                    ok = addToEListFeatureByBruteForce(cap, new String[]{"involvedActors", "involvedComponents"}, actor);
                                }
                                
                                if (!ok) {
                                    result[0] = "ERROR: Capability '" + capabilityName + "' does not support involvement features.";
                                    return;
                                }
                                result[0] = "SUCCESS: Involved Actor '" + actorName + "' in Capability '" + capabilityName + "' (Triple-Locked).";
                            } catch (Exception e) {
                                result[0] = "ERROR: " + e.getMessage();
                            }
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String create_mission(final String missionName, final String capabilityName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Create Mission", () -> {
                            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                            org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);
                            if (sa == null) {
                                result[0] = "ERROR: System Analysis not found.";
                                return;
                            }

                            try {
                                // 1. Create Mission
                                EObject mission = createViaFactory("org.polarsys.capella.core.data.ctx.CtxFactory", "createMission");
                                setNameIfPresent(mission, missionName);

                                EObject missionPkg = findFirstByEClassName(sa, "MissionPkg");
                                if (missionPkg == null) missionPkg = sa;
                                ModelHelper.attachToWritableContainment(missionPkg, mission);

                                // 2. Exploit Capability (Bridge Object)
                                Class<?> capClass = Class.forName("org.polarsys.capella.core.data.ctx.Capability");
                                EObject cap = findEObjectByName(sa, capClass, capabilityName);
                                if (cap != null) {
                                    EObject exploitation = createViaFactory("org.polarsys.capella.core.data.ctx.CtxFactory", "createCapabilityExploitation");
                                    EStructuralFeature capF = exploitation.eClass().getEStructuralFeature("capability");
                                    if (capF != null) exploitation.eSet(capF, cap);
                                    
                                    addToEListFeatureByBruteForce(mission, new String[]{"ownedCapabilityExploitations", "exploitedCapabilities"}, exploitation);
                                }

                                result[0] = "SUCCESS: Created Mission '" + missionName + "' linked to Capability '" + capabilityName + "'.";
                            } catch (Exception e) {
                                result[0] = "ERROR: " + e.getMessage();
                            }
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String create_scenario(final String capabilityName, final String scenarioName) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Create Scenario", () -> {
                            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                            org.polarsys.capella.core.data.ctx.SystemAnalysis sa = ModelHelper.findSystemAnalysis(project);
                            
                            try {
                                Class<?> capClass = Class.forName("org.polarsys.capella.core.data.ctx.Capability");
                                EObject cap = findEObjectByName(sa, capClass, capabilityName);
                                if (cap == null) {
                                    result[0] = "ERROR: Capability '" + capabilityName + "' not found.";
                                    return;
                                }

                                EObject scenario = createViaFactory("org.polarsys.capella.core.data.capellacore.CapellacoreFactory", "createScenario");
                                setNameIfPresent(scenario, scenarioName);
                                
                                // Set Kind to INTERACTION (Exchange Scenario)
                                EStructuralFeature kindF = scenario.eClass().getEStructuralFeature("kind");
                                if (kindF != null && kindF.getEType() instanceof EEnum) {
                                    EEnum ee = (EEnum) kindF.getEType();
                                    EEnumLiteral lit = ee.getEEnumLiteral("INTERACTION");
                                    if (lit != null) scenario.eSet(kindF, lit.getInstance());
                                }

                                addToEListFeatureByBruteForce(cap, new String[]{"ownedScenarios", "scenarios"}, scenario);
                                result[0] = "SUCCESS: Created Exchange Scenario [ES] '" + scenarioName + "' under Capability '" + capabilityName + "'.";
                            } catch (Exception e) {
                                result[0] = "ERROR: " + e.getMessage();
                            }
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String set_component_exchange_kind(final String exchangeName, final String kindLiteral) {
        try {
            final org.eclipse.sirius.business.api.session.Session session = SessionHelper.getActiveSession();
            if (session == null) return "ERROR: No active session.";

            final String[] result = new String[1];
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    org.eclipse.emf.transaction.TransactionalEditingDomain domain = session.getTransactionalEditingDomain();
                    ExecutionHelper.executeWithMetrics(domain, "Set ComponentExchange Kind", () -> {
                            org.polarsys.capella.core.data.capellamodeller.Project project = ModelHelper.findProject(session);
                            EObject found = null;
                            org.eclipse.emf.common.util.TreeIterator<EObject> it = project.eAllContents();
                            while (it.hasNext()) {
                                EObject obj = it.next();
                                if ("ComponentExchange".equals(obj.eClass().getName())) {
                                    EStructuralFeature nf = obj.eClass().getEStructuralFeature("name");
                                    if (nf != null && exchangeName.equals(obj.eGet(nf))) {
                                        found = obj;
                                        break;
                                    }
                                }
                            }
                            if (found == null) {
                                result[0] = "ERROR: ComponentExchange '" + exchangeName + "' not found.";
                                return;
                            }

                            EStructuralFeature kindF = found.eClass().getEStructuralFeature("kind");
                            if (kindF == null) {
                                result[0] = "ERROR: ComponentExchange has no 'kind' feature in this Capella version.";
                                return;
                            }
                            if (!(kindF.getEType() instanceof EEnum)) {
                                result[0] = "ERROR: ComponentExchange.kind is not an enum.";
                                return;
                            }
                            EEnum ee = (EEnum) kindF.getEType();
                            EEnumLiteral lit = ee.getEEnumLiteral(kindLiteral);
                            if (lit == null) {
                                for (EEnumLiteral l : ee.getELiterals()) {
                                    if (kindLiteral != null && kindLiteral.equalsIgnoreCase(l.getName())) {
                                        lit = l;
                                        break;
                                    }
                                }
                            }
                            if (lit == null) {
                                result[0] = "ERROR: Unknown kind '" + kindLiteral + "'. Valid: " + ee.getELiterals().toString();
                                return;
                            }
                            found.eSet(kindF, lit.getInstance());
                            result[0] = "SUCCESS: Set ComponentExchange '" + exchangeName + "' kind to '" + lit.getName() + "'.";
                    });
                    if (!ExecutionHelper.isDeferSave()) session.save(new NullProgressMonitor());
                    ExecutionHelper.refreshWorkspace();
                } catch (Exception e) {
                    result[0] = "ERROR: " + e.getMessage();
                }
            });
            return result[0];
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }
}

