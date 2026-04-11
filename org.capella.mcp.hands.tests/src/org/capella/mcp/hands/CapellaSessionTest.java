package org.capella.mcp.hands;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import org.polarsys.capella.core.data.capellacore.CapellacoreFactory;

/**
 * Diagnostic tests for Capella Tools.
 * Tests are separated to identify which specific ARCADIA tool fails in CI.
 */
public class CapellaSessionTest {

    private CapellaEntryPoint entryPoint;
    private static final String PROJECT_NAME = "TestCI_" + System.currentTimeMillis();

    @Before
    public void setUp() {
        entryPoint = new CapellaEntryPoint();
    }

    @Test
    public void test01_CapellaFactory() {
        assertNotNull("Capella Factory should be available on classpath", CapellacoreFactory.eINSTANCE);
    }

    @Test
    public void test02_Ping() {
        String result = entryPoint.ping();
        System.out.println("Ping Result: " + result);
        assertTrue("Ping failed: " + result, result.toLowerCase().contains("pong") || result.contains("online"));
    }

    private boolean isHeadless() {
        try {
            return !org.eclipse.ui.PlatformUI.isWorkbenchRunning();
        } catch (Throwable t) {
            return true;
        }
    }

    @Test
    public void test03_ProjectCreation() {
        if (isHeadless()) {
            System.out.println("Skipping test03_ProjectCreation: UI required for Capella project creation.");
            return;
        }
        String result = entryPoint.createCapellaProject(PROJECT_NAME);
        System.out.println("Create Project Result: " + result);
        assertTrue("Project creation failed: " + result, result.startsWith("SUCCESS"));
    }

    @Test
    public void test04_SessionOpening() {
        if (isHeadless()) {
            System.out.println("Skipping test04_SessionOpening: UI required for Sirius session.");
            return;
        }
        String result = entryPoint.openSession(PROJECT_NAME);
        System.out.println("Open Session Result: " + result);
        assertTrue("Session opening failed: " + result, result.startsWith("SUCCESS"));
    }

    @Test
    public void test05_SystemAnalysisLayer() {
        if (isHeadless()) {
            System.out.println("Skipping test05_SystemAnalysisLayer (Headless CI)");
            return;
        }
        String res1 = entryPoint.createSystemComponent("CI_Component");
        String res2 = entryPoint.createSystemFunction("CI_Function");
        assertTrue(res1.startsWith("SUCCESS"));
        assertTrue(res2.startsWith("SUCCESS"));
    }

    @Test
    public void test06_TransitionAndLA() {
        if (isHeadless()) {
            System.out.println("Skipping test06_TransitionAndLA (Headless CI)");
            return;
        }
        String res = entryPoint.createLogicalComponent("CI_Logical");
        assertTrue(res.startsWith("SUCCESS"));
    }

    @Test
    public void test07_DiagramCreation() {
        if (isHeadless()) {
            System.out.println("Skipping test07_DiagramCreation (Headless CI)");
            return;
        }
        String res = entryPoint.createLogicalArchitectureBlank("CI_LAB");
        assertTrue(res.startsWith("SUCCESS"));
    }

    @Test
    public void test08_PhysicalArchitectureMerged() {
        if (isHeadless()) {
            System.out.println("Skipping test08_PhysicalArchitectureMerged (Headless CI)");
            return;
        }
        // Test createPhysicalFunction + allocate in one go
        String res = entryPoint.createAndAllocatePhysicalFunction("CI_Merged_PF", "CI_Logical");
        assertTrue("Merged PF creation failed: " + res, res.contains("SUCCESS"));

        // Test PA hardware module workflow
        String hwRes = entryPoint.createPaHardwareModule("CI_PAB", "CI_Node", "CI_Logical", "");
        assertTrue("PA HW module creation failed: " + hwRes, hwRes.contains("SUCCESS"));
    }

    @Test
    public void test09_BatchExecution() {
        if (isHeadless()) {
            System.out.println("Skipping test09_BatchExecution (Headless CI)");
            return;
        }
        java.util.List<String> methodNames = new java.util.ArrayList<>();
        java.util.List<java.util.List<String>> allArgs = new java.util.ArrayList<>();

        methodNames.add("createLogicalComponent");
        java.util.List<String> args1 = new java.util.ArrayList<>();
        args1.add("Batch_Comp_1");
        allArgs.add(args1);

        methodNames.add("createLogicalComponent");
        java.util.List<String> args2 = new java.util.ArrayList<>();
        args2.add("Batch_Comp_2");
        allArgs.add(args2);

        String result = entryPoint.executeBatchCalls(methodNames, allArgs, false);
        System.out.println("Batch Result: " + result);
        assertTrue("Batch execution failed: " + result, result.contains("SUCCESS"));
        assertTrue("Batch log should indicate execution count", result.contains("Executed: 2 / 2"));
    }

    @Test
    public void test10_MockTestbench() {
        String result = entryPoint.mock_testing_python_testbench();
        assertTrue(result.contains("SUCCESS"));
    }
}
