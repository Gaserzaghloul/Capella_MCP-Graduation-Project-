package org.capella.mcp.hands;

import org.eclipse.ui.IStartup;
import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;
import py4j.GatewayServer;

/**
 * The activator class controls the plug-in life cycle
 */
public class Activator implements BundleActivator, IStartup {

    private static BundleContext context;
    private GatewayServer gatewayServer;

    @Override
    public void earlyStartup() {
        // This method is called by the UI startup extension point
        // OSGi will already call start() automatically.
    }

    static BundleContext getContext() {
        return context;
    }

    public void start(BundleContext bundleContext) throws Exception {
        Activator.context = bundleContext;

        System.out.println("========================================");
        System.out.println("👻 [CAPELLA HANDS] Plugin Starting...");
        System.out.println("========================================");

        // Create the entry point object that Python will call
        CapellaEntryPoint entryPoint = new CapellaEntryPoint();

        // Start the Py4J Gateway Server on port 25333
        gatewayServer = new GatewayServer(entryPoint, 25333);
        gatewayServer.start();

        System.out.println("✅ [CAPELLA HANDS] Gateway Server Started on Port 25333");
        System.out.println("   Waiting for Python Brain connection...");
        System.out.println("========================================");
    }

    public void stop(BundleContext bundleContext) throws Exception {
        Activator.context = null;

        if (gatewayServer != null) {
            gatewayServer.shutdown();
            System.out.println("🛑 [CAPELLA HANDS] Gateway Server Stopped");
        }
    }
}
