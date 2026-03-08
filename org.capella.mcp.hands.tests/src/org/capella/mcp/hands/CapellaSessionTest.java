package org.capella.mcp.hands;

import static org.junit.Assert.assertNotNull;
import org.junit.Test;
import org.polarsys.capella.core.data.capellacore.CapellacoreFactory;

public class CapellaSessionTest {

    @Test
    public void testCapellaFactory() {
        // Simple test to verify Capella classes are on the classpath
        assertNotNull(CapellacoreFactory.eINSTANCE);
    }

    @Test
    public void testMockTestingPythonTestbench() {
        CapellaEntryPoint entryPoint = new CapellaEntryPoint();
        String result = entryPoint.mock_testing_python_testbench();
        assertNotNull(result);
        org.junit.Assert.assertTrue(result.contains("SUCCESS"));
    }
}
