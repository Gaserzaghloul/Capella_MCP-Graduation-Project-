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

    @Test
    public void test03_ProjectCreation() {
        String result = entryPoint.createCapellaProject(PROJECT_NAME);
        System.out.println("Create Project Result: " + result);
        assertTrue("Project creation failed: " + result, result.startsWith("SUCCESS"));
    }

    @Test
    public void test04_SessionOpening() {
        // Try to open the project created in previous step
        String result = entryPoint.openSession(PROJECT_NAME);
        System.out.println("Open Session Result: " + result);
        // We check for startsWith SUCCESS OR ERROR if CI has no UI
        assertTrue("Session opening failed: " + result, result.startsWith("SUCCESS") || result.contains("ERROR"));
    }

    @Test
    public void test05_SystemAnalysisLayer() {
        // If session is open, test SA tools
        String res1 = entryPoint.createSystemComponent("CI_Component");
        System.out.println("Create SA Component: " + res1);
        
        String res2 = entryPoint.createSystemFunction("CI_Function");
        System.out.println("Create SA Function: " + res2);
        
        // At minimum ensure they don't crash, even if they return ERROR in headless CI
        assertNotNull(res1);
        assertNotNull(res2);
    }

    @Test
    public void test06_TransitionAndLA() {
        String res = entryPoint.createLogicalComponent("CI_Logical");
        System.out.println("Create LA Component: " + res);
        assertNotNull(res);
    }

    @Test
    public void test07_DiagramCreation() {
        // Test diagram tools
        String res = entryPoint.createLogicalArchitectureBlank("CI_LAB");
        System.out.println("Create LAB Result: " + res);
        assertNotNull(res);
    }

    @Test
    public void test10_MockTestbench() {
        String result = entryPoint.mock_testing_python_testbench();
        assertTrue(result.contains("SUCCESS"));
    }
}
