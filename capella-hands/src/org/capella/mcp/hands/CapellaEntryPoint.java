package org.capella.mcp.hands;

import java.util.Collection;
import org.eclipse.sirius.business.api.session.Session;
import org.eclipse.sirius.business.api.session.SessionManager;
import org.eclipse.emf.ecore.EObject;
import org.polarsys.capella.core.data.capellamodeller.SystemEngineering;
import org.polarsys.capella.core.data.capellamodeller.Project;
import org.polarsys.capella.core.data.capellamodeller.ModelRoot;
import org.polarsys.capella.core.data.la.LogicalArchitecture;
import org.polarsys.capella.core.data.la.LogicalComponent;
import org.polarsys.capella.core.data.la.LogicalComponentPkg;
import org.polarsys.capella.core.data.la.LaFactory;
import org.polarsys.capella.core.data.pa.PhysicalArchitecture;
import org.polarsys.capella.core.data.pa.PhysicalComponent;
import org.polarsys.capella.core.data.pa.PhysicalComponentPkg;
import org.polarsys.capella.core.data.pa.PaFactory;
import org.eclipse.sirius.business.api.dialect.DialectManager;
import org.eclipse.sirius.viewpoint.DRepresentation;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.PlatformUI;

/**
 * Entry point exposed to Python via Py4J.
 * This class provides methods that Python can call to control Capella.
 */
public class CapellaEntryPoint {

    private Session getActiveSession() {
        System.out.println("[JAVA] 🔍 Searching for active Capella sessions...");
        try {
            Collection<Session> sessions = SessionManager.INSTANCE.getSessions();
            if (sessions == null || sessions.isEmpty()) {
                System.err.println(
                        "[JAVA] ⚠️ No Sirius sessions found! Make sure you have opened a project (.aird file) in the Runtime Workbench.");
                return null;
            }

            System.out.println("[JAVA] 📡 Found " + sessions.size() + " managed session(s).");
            // Prioritize the first one for now
            Session session = sessions.iterator().next();
            System.out.println("[JAVA] ✅ Selected Session: " + session.getID());
            return session;
        } catch (Exception e) {
            System.err.println("[JAVA] ❌ Error during session discovery: " + e.getMessage());
            return null;
        }
    }

    /**
     * Test method to verify the connection from Python
     */
    public String ping() {
        System.out.println("[JAVA] Received ping from Python");
        return "Pong from Capella Hands! 🎯";
    }

    /**
     * Create a new Logical Component in the active Capella model
     * 
     * @param name The name of the component to create
     * @return Status message
     */
    public String createLogicalComponent(final String name) {
        try {
            System.out.println("[JAVA] 🏗️ Creating Logical Component: " + name);

            final Session session = getActiveSession();
            if (session == null) {
                return "ERROR: No active Capella session found. Please open a project first.";
            }

            org.polarsys.capella.common.ef.ExecutionManager executionManager = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                    .getInstance().getExecutionManager(session.getTransactionalEditingDomain());

            executionManager.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                @Override
                public void run() {
                    try {
                        // Robustly find the Project root across all semantic resources
                        Project project = null;
                        for (org.eclipse.emf.ecore.resource.Resource resource : session.getSemanticResources()) {
                            for (EObject content : resource.getContents()) {
                                if (content instanceof Project) {
                                    project = (Project) content;
                                    break;
                                }
                            }
                            if (project != null)
                                break;
                        }

                        if (project == null) {
                            System.err.println(
                                    "[JAVA] ❌ Could not find a Capella Project in the session semantic resources.");
                            return;
                        }

                        LogicalArchitecture la = null;
                        for (org.polarsys.capella.core.data.capellamodeller.ModelRoot model : project
                                .getOwnedModelRoots()) {
                            if (model instanceof SystemEngineering) {
                                for (org.polarsys.capella.core.data.capellacore.ModellingArchitecture root : ((SystemEngineering) model)
                                        .getOwnedArchitectures()) {
                                    if (root instanceof LogicalArchitecture) {
                                        la = (LogicalArchitecture) root;
                                        break;
                                    }
                                }
                            }
                            if (la != null)
                                break;
                        }

                        if (la != null) {
                            LogicalComponent component = LaFactory.eINSTANCE.createLogicalComponent();
                            component.setName(name);

                            // Locate the Logical Component package
                            LogicalComponentPkg pkg = la.getOwnedLogicalComponentPkg();
                            if (pkg == null) {
                                pkg = LaFactory.eINSTANCE.createLogicalComponentPkg();
                                pkg.setName("Logical Components");
                                la.setOwnedLogicalComponentPkg(pkg);
                            }
                            pkg.getOwnedLogicalComponents().add(component);
                            System.out.println("[JAVA] ✅ Component added to model: " + name);

                            // Force save to ensure UI sees the change
                            System.out.println("[JAVA] 💾 Saving session...");
                            session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                            System.out.println("[JAVA] ✅ Session saved.");
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                @Override
                public boolean isReadOnly() {
                    return false;
                }
            });

            String result = "SUCCESS: Created Logical Component '" + name + "' in active model.";
            System.out.println("[JAVA] ✅ " + result);
            return result;

        } catch (Exception e) {
            String error = "ERROR: " + e.getMessage();
            e.printStackTrace();
            return error;
        }
    }

    /**
     * Get the current model state (for verification)
     * 
     * @return Model information as string
     */
    /**
     * Create a new Physical Component in the active Capella model
     */
    public String createPhysicalComponent(final String name) {
        try {
            System.out.println("[JAVA] 🏗️ Creating Physical Component: " + name);
            final Session session = getActiveSession();
            if (session == null)
                return "ERROR: No active session.";

            org.polarsys.capella.common.ef.ExecutionManager executionManager = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                    .getInstance().getExecutionManager(session.getTransactionalEditingDomain());

            executionManager.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                @Override
                public void run() {
                    try {
                        Project project = null;
                        for (org.eclipse.emf.ecore.resource.Resource resource : session.getSemanticResources()) {
                            for (EObject content : resource.getContents()) {
                                if (content instanceof Project) {
                                    project = (Project) content;
                                    break;
                                }
                            }
                            if (project != null)
                                break;
                        }

                        if (project == null)
                            return;

                        PhysicalArchitecture pa = null;
                        for (org.polarsys.capella.core.data.capellamodeller.ModelRoot model : project
                                .getOwnedModelRoots()) {
                            if (model instanceof SystemEngineering) {
                                for (org.polarsys.capella.core.data.capellacore.ModellingArchitecture root : ((SystemEngineering) model)
                                        .getOwnedArchitectures()) {
                                    if (root instanceof PhysicalArchitecture) {
                                        pa = (PhysicalArchitecture) root;
                                        break;
                                    }
                                }
                            }
                            if (pa != null)
                                break;
                        }

                        if (pa != null) {
                            PhysicalComponent component = PaFactory.eINSTANCE.createPhysicalComponent();
                            component.setName(name);

                            PhysicalComponentPkg pkg = pa.getOwnedPhysicalComponentPkg();
                            if (pkg == null) {
                                pkg = PaFactory.eINSTANCE.createPhysicalComponentPkg();
                                pkg.setName("Physical Components");
                                pa.setOwnedPhysicalComponentPkg(pkg);
                            }
                            pkg.getOwnedPhysicalComponents().add(component);
                            session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                            refreshOpenDiagrams();
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                @Override
                public boolean isReadOnly() {
                    return false;
                }
            });
            return "SUCCESS: Created Physical Component '" + name + "'.";
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    /**
     * Force refresh all open Sirius diagrams
     */
    public String refreshOpenDiagrams() {
        System.out.println("[JAVA] 🔄 Refreshing all open diagrams...");
        try {
            final Session session = getActiveSession();
            if (session == null)
                return "No active session.";

            // Run in UI thread
            PlatformUI.getWorkbench().getDisplay().asyncExec(() -> {
                for (DRepresentation representation : DialectManager.INSTANCE.getAllRepresentations(session)) {
                    DialectManager.INSTANCE.refresh(representation, new org.eclipse.core.runtime.NullProgressMonitor());
                }
            });
            return "SUCCESS: Refresh triggered.";
        } catch (Exception e) {
            return "ERROR: " + e.getMessage();
        }
    }

    public String getModelInfo() {
        System.out.println("[JAVA] 📊 Generating model status report");
        try {
            Collection<Session> sessions = SessionManager.INSTANCE.getSessions();
            if (sessions == null || sessions.isEmpty()) {
                return "STATUS: No managed sessions found. Action Required: Open a .aird file in the Project Explorer.";
            }

            StringBuilder sb = new StringBuilder();
            sb.append("STATUS: Found ").append(sessions.size()).append(" sessions.\n");
            int i = 1;
            for (Session s : sessions) {
                sb.append("  Session ").append(i++).append(": ").append(s.getSessionResource().getURI().toString())
                        .append(" [Opened: ")
                        .append(s.isOpen()).append("]\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return "ERROR: Failure during status generation: " + e.getMessage();
        }
    }

    /**
     * Open a specific Capella session (project) by name.
     * Assumes standard structure: ProjectName/ProjectName.aird
     * 
     * @param projectName The name of the project in the workspace
     * @return Status message
     */
    public String openSession(String projectName) {
        System.out.println("[JAVA] 📂 Request to open session for project: " + projectName);
        try {
            // Check if project exists in workspace
            org.eclipse.core.resources.IProject project = org.eclipse.core.resources.ResourcesPlugin.getWorkspace()
                    .getRoot().getProject(projectName);
            if (!project.exists()) {
                return "ERROR: Project '" + projectName + "' not found in workspace.";
            }

            // Construct expected analysis URI
            org.eclipse.emf.common.util.URI sessionURI = org.eclipse.emf.common.util.URI
                    .createPlatformResourceURI(projectName + "/" + projectName + ".aird", true);

            // Open session
            Session session = SessionManager.INSTANCE.getSession(sessionURI,
                    new org.eclipse.core.runtime.NullProgressMonitor());

            if (session != null) {
                if (!session.isOpen()) {
                    session.open(new org.eclipse.core.runtime.NullProgressMonitor());
                }
                return "SUCCESS: Session opened for " + projectName;
            }

            return "ERROR: Could not retrieve session for " + projectName;

        } catch (Exception e) {
            e.printStackTrace();
            return "ERROR: Failed to open session: " + e.getMessage();
        }
    }

    /**
     * Create a new Capella Project
     * 
     * @param projectName Name of the new project
     * @return Status message
     */
    /**
     * Create a new Capella Project
     * 
     * @param projectName Name of the new project
     * @return Status message
     */
    public String createCapellaProject(String projectName) {
        System.out.println("[JAVA] 🏗️ Creating new Capella Project: " + projectName);
        try {
            // Check if project already exists
            org.eclipse.core.resources.IProject project = org.eclipse.core.resources.ResourcesPlugin.getWorkspace()
                    .getRoot().getProject(projectName);
            if (project.exists()) {
                return "ERROR: Project '" + projectName + "' already exists.";
            }

            // Use the Capella Project Wizard helper
            // We use the default SingletonComponents approach
            org.polarsys.capella.core.platform.sirius.ui.project.operations.ProjectSessionCreationHelper helper = new org.polarsys.capella.core.platform.sirius.ui.project.operations.ProjectSessionCreationHelper(
                    true, // EPBS
                    true // OPA
            );

            // Execute in a runnable to handle the monitor
            // We need to run this in the UI thread because it might trigger UI events
            // (Perspective switch, etc.)
            final String[] result = new String[1];

            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    helper.createFullProject(
                            projectName,
                            null, // default location (workspace)
                            java.util.Collections.emptyList(), // no referenced projects
                            org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelection.getViewpoints("capella"), // default
                                                                                                                      // viewpoints
                            new org.eclipse.core.runtime.NullProgressMonitor());
                    result[0] = "SUCCESS: Project '" + projectName + "' created.";
                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: Failed to create project: " + e.getMessage();
                }
            });

            return result[0];

        } catch (Exception e) {
            e.printStackTrace();
            return "ERROR: " + e.getMessage();
        }
    }

    /**
     * Create a new Logical Architecture Blank (LAB) diagram.
     * 
     * @param diagramName Name of the new diagram
     * @return Status message
     */
    public String createLogicalArchitectureBlank(String diagramName) {
        System.out.println("[JAVA] 📊 Creating LAB Diagram: " + diagramName);
        try {
            final Session session = getActiveSession();
            if (session == null) {
                return "ERROR: No active session.";
            }

            final String[] result = new String[1];

            // Run in UI thread for safety with Sirius
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    // 1. Find Logical Architecture Root
                    LogicalArchitecture la = null;
                    Project project = null;

                    // Locate LA using the same logic as createLogicalComponent
                    for (org.eclipse.emf.ecore.resource.Resource resource : session.getSemanticResources()) {
                        for (EObject content : resource.getContents()) {
                            if (content instanceof Project) {
                                project = (Project) content;
                                break;
                            }
                        }
                    }

                    if (project != null) {
                        for (ModelRoot model : project.getOwnedModelRoots()) {
                            if (model instanceof SystemEngineering) {
                                for (org.polarsys.capella.core.data.capellacore.ModellingArchitecture root : ((SystemEngineering) model)
                                        .getOwnedArchitectures()) {
                                    if (root instanceof LogicalArchitecture) {
                                        la = (LogicalArchitecture) root;
                                        break;
                                    }
                                }
                            }
                        }
                    }

                    if (la == null) {
                        result[0] = "ERROR: Could not find Logical Architecture root.";
                        return;
                    }

                    // 2. Determine the correct semantic root for the LAB diagram
                    // The LAB diagram usually expects a LogicalComponentPkg or LogicalComponent
                    EObject targetRoot = la;
                    if (la.getOwnedLogicalComponentPkg() != null) {
                        targetRoot = la.getOwnedLogicalComponentPkg();
                        System.out.println("[JAVA] 🎯 Using LogicalComponentPkg as target root: " + targetRoot);
                    } else {
                        System.out.println("[JAVA] ⚠️ LogicalComponentPkg not found, using LogicalArchitecture root.");
                    }

                    // 2. Find the Description
                    org.eclipse.sirius.viewpoint.description.RepresentationDescription labDescription = null;
                    Collection<org.eclipse.sirius.viewpoint.description.RepresentationDescription> descriptions = DialectManager.INSTANCE
                            .getAvailableRepresentationDescriptions(session.getSelectedViewpoints(false), targetRoot);

                    System.out.println("[JAVA] 🔎 Available Representations for " + la.getName() + ":");
                    for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : descriptions) {
                        System.out.println(
                                "[JAVA]    - Name: '" + desc.getName() + "', Label: '" + desc.getLabel() + "'");

                        // "Logical Architecture Blank" is the standard name
                        if ("Logical Architecture Blank".equals(desc.getName())
                                || "Logical Architecture Blank".equals(desc.getLabel())) {
                            labDescription = desc;
                        }
                    }

                    if (labDescription == null) {
                        // Diagnostic: Check all viewpoints
                        System.out.println("[JAVA] 🔎 Checking all registered viewpoints for LAB description...");
                        for (org.eclipse.sirius.viewpoint.description.Viewpoint vp : org.eclipse.sirius.business.api.componentization.ViewpointRegistry
                                .getInstance().getViewpoints()) {
                            System.out.println("[JAVA]    - Viewpoint: " + vp.getName());
                            if ("Logical Architecture".equals(vp.getName())) {
                                for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : vp
                                        .getOwnedRepresentations()) {
                                    System.out.println("[JAVA]        * Representation: " + desc.getName() + " (Label: "
                                            + desc.getLabel() + ")");
                                    if ("Logical Architecture Blank".equals(desc.getName())
                                            || "Logical Architecture Blank".equals(desc.getLabel())) {
                                        System.out.println(
                                                "[JAVA] ✨ Found LAB description in registry but it was not 'available' for the target root.");
                                        labDescription = desc;
                                    }
                                }
                            }
                        }
                    }

                    if (labDescription == null) {
                        // Try to activate the viewpoint if missing
                        System.out.println(
                                "[JAVA] ⚠️ LAB not found. Attempting to activate 'Logical Architecture' viewpoint...");

                        org.eclipse.sirius.viewpoint.description.Viewpoint logicalViewpoint = null;
                        for (org.eclipse.sirius.viewpoint.description.Viewpoint vp : org.eclipse.sirius.business.api.componentization.ViewpointRegistry
                                .getInstance().getViewpoints()) {
                            if ("Logical Architecture".equals(vp.getName())) {
                                logicalViewpoint = vp;
                                break;
                            }
                        }

                        if (logicalViewpoint != null) {
                            // Use ViewpointSelectionCallback to activate
                            org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelectionCallback callback = new org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelectionCallback();
                            callback.selectViewpoint(logicalViewpoint, session,
                                    new org.eclipse.core.runtime.NullProgressMonitor());

                            System.out.println("[JAVA] ✅ Activated 'Logical Architecture' viewpoint.");

                            // Retry search with specific target root
                            descriptions = DialectManager.INSTANCE
                                    .getAvailableRepresentationDescriptions(session.getSelectedViewpoints(false),
                                            targetRoot);
                            for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : descriptions) {
                                if ("Logical Architecture Blank".equals(desc.getName())
                                        || "Logical Architecture Blank".equals(desc.getLabel())) {
                                    labDescription = desc;
                                    break;
                                }
                            }
                        }
                    }

                    if (labDescription == null) {
                        result[0] = "ERROR: Could not find 'Logical Architecture Blank' description. Check Eclipse console for detailed available designs.";
                        return;
                    }

                    // 3. Create Representation
                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = labDescription;
                    final EObject finalRoot = targetRoot;
                    final DRepresentation[] representationResult = new DRepresentation[1];

                    System.out.println("[JAVA] 💾 Executing diagram creation inside transaction...");
                    org.polarsys.capella.common.ef.ExecutionManager executionManager = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance().getExecutionManager(session.getTransactionalEditingDomain());

                    executionManager.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            representationResult[0] = DialectManager.INSTANCE.createRepresentation(diagramName,
                                    finalRoot,
                                    finalDesc, session, new org.eclipse.core.runtime.NullProgressMonitor());

                            if (representationResult[0] != null) {
                                System.out.println("[JAVA] ✅ Diagram created. Refreshing and saving...");
                                DialectManager.INSTANCE.refresh(representationResult[0],
                                        new org.eclipse.core.runtime.NullProgressMonitor());
                                try {
                                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                                } catch (Exception e) {
                                    System.err.println(
                                            "[JAVA] ❌ Error saving session inside transaction: " + e.getMessage());
                                }
                            }
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
                    });

                    DRepresentation representation = representationResult[0];

                    if (representation != null) {
                        result[0] = "SUCCESS: Created diagram '" + representation.getName() + "'";
                    } else {
                        result[0] = "ERROR: Representation creation returned null (possibly description mismatch).";
                    }

                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            });

            return result[0];

        } catch (Exception e) {
            e.printStackTrace();
            return "ERROR: " + e.getMessage();
        }
    }

    /**
     * Create a new Physical Architecture Blank (PAB) diagram.
     * 
     * @param diagramName Name of the new diagram
     * @return Status message
     */
    public String createPhysicalArchitectureBlank(String diagramName) {
        System.out.println("[JAVA] 📊 Creating PAB Diagram: " + diagramName);
        try {
            final Session session = getActiveSession();
            if (session == null) {
                return "ERROR: No active session.";
            }

            final String[] result = new String[1];

            // Run in UI thread for safety with Sirius
            PlatformUI.getWorkbench().getDisplay().syncExec(() -> {
                try {
                    // 1. Find Physical Architecture Root
                    PhysicalArchitecture pa = null;
                    Project project = null;

                    for (org.eclipse.emf.ecore.resource.Resource resource : session.getSemanticResources()) {
                        for (EObject content : resource.getContents()) {
                            if (content instanceof Project) {
                                project = (Project) content;
                                break;
                            }
                        }
                    }

                    if (project != null) {
                        for (ModelRoot model : project.getOwnedModelRoots()) {
                            if (model instanceof SystemEngineering) {
                                for (org.polarsys.capella.core.data.capellacore.ModellingArchitecture root : ((SystemEngineering) model)
                                        .getOwnedArchitectures()) {
                                    if (root instanceof PhysicalArchitecture) {
                                        pa = (PhysicalArchitecture) root;
                                        break;
                                    }
                                }
                            }
                        }
                    }

                    if (pa == null) {
                        result[0] = "ERROR: Could not find Physical Architecture root.";
                        return;
                    }

                    // 2. Determine the correct semantic root for the PAB diagram
                    // The PAB diagram usually expects a PhysicalComponentPkg or PhysicalComponent
                    EObject targetRoot = pa;
                    if (pa.getOwnedPhysicalComponentPkg() != null) {
                        targetRoot = pa.getOwnedPhysicalComponentPkg();
                        System.out.println("[JAVA] 🎯 Using PhysicalComponentPkg as target root: " + targetRoot);
                    } else {
                        System.out
                                .println("[JAVA] ⚠️ PhysicalComponentPkg not found, using PhysicalArchitecture root.");
                    }

                    // 3. Find the Description
                    org.eclipse.sirius.viewpoint.description.RepresentationDescription pabDescription = null;
                    Collection<org.eclipse.sirius.viewpoint.description.RepresentationDescription> descriptions = DialectManager.INSTANCE
                            .getAvailableRepresentationDescriptions(session.getSelectedViewpoints(false), targetRoot);

                    System.out.println("[JAVA] 🔎 Available Representations for " + pa.getName() + ":");
                    for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : descriptions) {
                        System.out.println(
                                "[JAVA]    - Name: '" + desc.getName() + "', Label: '" + desc.getLabel() + "'");

                        if ("Physical Architecture Blank".equals(desc.getName())
                                || "Physical Architecture Blank".equals(desc.getLabel())) {
                            pabDescription = desc;
                        }
                    }

                    if (pabDescription == null) {
                        // Diagnostic: Check all viewpoints
                        System.out.println("[JAVA] 🔎 Checking all registered viewpoints for PAB description...");
                        for (org.eclipse.sirius.viewpoint.description.Viewpoint vp : org.eclipse.sirius.business.api.componentization.ViewpointRegistry
                                .getInstance().getViewpoints()) {
                            if ("Physical Architecture".equals(vp.getName())) {
                                for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : vp
                                        .getOwnedRepresentations()) {
                                    if ("Physical Architecture Blank".equals(desc.getName())
                                            || "Physical Architecture Blank".equals(desc.getLabel())) {
                                        System.out.println(
                                                "[JAVA] ✨ Found PAB description in registry but it was not 'available' for the target root.");
                                        pabDescription = desc;
                                    }
                                }
                            }
                        }
                    }

                    if (pabDescription == null) {
                        // Try to activate the viewpoint if missing
                        System.out.println(
                                "[JAVA] ⚠️ PAB not found. Attempting to activate 'Physical Architecture' viewpoint...");

                        org.eclipse.sirius.viewpoint.description.Viewpoint physicalViewpoint = null;
                        for (org.eclipse.sirius.viewpoint.description.Viewpoint vp : org.eclipse.sirius.business.api.componentization.ViewpointRegistry
                                .getInstance().getViewpoints()) {
                            if ("Physical Architecture".equals(vp.getName())) {
                                physicalViewpoint = vp;
                                break;
                            }
                        }

                        if (physicalViewpoint != null) {
                            org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelectionCallback callback = new org.eclipse.sirius.ui.business.api.viewpoint.ViewpointSelectionCallback();
                            callback.selectViewpoint(physicalViewpoint, session,
                                    new org.eclipse.core.runtime.NullProgressMonitor());

                            System.out.println("[JAVA] ✅ Activated 'Physical Architecture' viewpoint.");

                            descriptions = DialectManager.INSTANCE
                                    .getAvailableRepresentationDescriptions(session.getSelectedViewpoints(false),
                                            targetRoot);
                            for (org.eclipse.sirius.viewpoint.description.RepresentationDescription desc : descriptions) {
                                if ("Physical Architecture Blank".equals(desc.getName())
                                        || "Physical Architecture Blank".equals(desc.getLabel())) {
                                    pabDescription = desc;
                                    break;
                                }
                            }
                        }
                    }

                    if (pabDescription == null) {
                        result[0] = "ERROR: Could not find 'Physical Architecture Blank' description.";
                        return;
                    }

                    // 4. Create Representation
                    final org.eclipse.sirius.viewpoint.description.RepresentationDescription finalDesc = pabDescription;
                    final EObject finalRoot = targetRoot;
                    final DRepresentation[] representationResult = new DRepresentation[1];

                    System.out.println("[JAVA] 💾 Executing diagram creation inside transaction...");
                    org.polarsys.capella.common.ef.ExecutionManager executionManager = org.polarsys.capella.common.ef.ExecutionManagerRegistry
                            .getInstance().getExecutionManager(session.getTransactionalEditingDomain());

                    executionManager.execute(new org.polarsys.capella.common.ef.command.AbstractCommand() {
                        @Override
                        public void run() {
                            representationResult[0] = DialectManager.INSTANCE.createRepresentation(diagramName,
                                    finalRoot,
                                    finalDesc, session, new org.eclipse.core.runtime.NullProgressMonitor());

                            if (representationResult[0] != null) {
                                System.out.println("[JAVA] ✅ Diagram created. Refreshing and saving...");
                                DialectManager.INSTANCE.refresh(representationResult[0],
                                        new org.eclipse.core.runtime.NullProgressMonitor());
                                try {
                                    session.save(new org.eclipse.core.runtime.NullProgressMonitor());
                                } catch (Exception e) {
                                    System.err.println(
                                            "[JAVA] ❌ Error saving session inside transaction: " + e.getMessage());
                                }
                            }
                        }

                        @Override
                        public boolean isReadOnly() {
                            return false;
                        }
                    });

                    DRepresentation representation = representationResult[0];

                    if (representation != null) {
                        result[0] = "SUCCESS: Created diagram '" + representation.getName() + "'";
                    } else {
                        result[0] = "ERROR: Representation creation returned null.";
                    }

                } catch (Exception e) {
                    e.printStackTrace();
                    result[0] = "ERROR: " + e.getMessage();
                }
            });

            return result[0];

        } catch (Exception e) {
            e.printStackTrace();
            return "ERROR: " + e.getMessage();
        }
    }
}
