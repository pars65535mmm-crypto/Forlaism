package com.tyami.forlaism.backup;

import javax.management.MBeanServer;
import javax.management.ObjectName;
import javax.management.remote.JMXConnectorServer;
import javax.management.remote.JMXConnectorServerFactory;
import javax.management.remote.JMXServiceURL;
import javax.management.remote.rmi.RMIConnectorServer;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.RMIServerSocketFactory;
import java.util.HashMap;
import java.util.Map;

/** ループバックだけを listening する JMX ブリッジを立てる。 */
public final class ApostasiaJmxBridge {

    private static final String OBJECT_NAME = "com.tyami.forlaism:type=ApostasiaSentinel";
    private static boolean started;

    private ApostasiaJmxBridge() {}

    /** -Dforlaism.apostasia.jmx.port=0 で無効化できる。 */
    public static void init() {
        if (started) return;
        started = true;

        int port = Integer.getInteger("forlaism.apostasia.jmx.port", 9012);
        if (port <= 0) {
            ApostasiaExternalStore.log("JMX bridge disabled");
            return;
        }

        try {
            System.setProperty("java.rmi.server.hostname", "127.0.0.1");
            LocateRegistry.createRegistry(port, null, new LoopbackServerSocketFactory());

            JMXServiceURL url = new JMXServiceURL(
                    "service:jmx:rmi:///jndi/rmi://127.0.0.1:" + port + "/jmxrmi");
            Map<String, Object> env = new HashMap<>();
            env.put(RMIConnectorServer.RMI_SERVER_SOCKET_FACTORY_ATTRIBUTE, new LoopbackServerSocketFactory());

            JMXConnectorServer server = JMXConnectorServerFactory.newJMXConnectorServer(
                    url, env, ManagementFactory.getPlatformMBeanServer());
            server.start();

            MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
            mbs.registerMBean(new ApostasiaSentinel(), new ObjectName(OBJECT_NAME));
            ApostasiaExternalStore.log("JMX bridge started on 127.0.0.1:" + port);
        } catch (Throwable t) {
            ApostasiaExternalStore.log("JMX bridge failed: " + t);
        }
    }

    private static final class LoopbackServerSocketFactory implements RMIServerSocketFactory {
        @Override
        public ServerSocket createServerSocket(int port) throws IOException {
            return new ServerSocket(port, 0, InetAddress.getLoopbackAddress());
        }
    }
}
