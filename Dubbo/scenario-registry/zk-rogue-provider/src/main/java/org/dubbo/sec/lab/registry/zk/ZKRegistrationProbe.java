package org.dubbo.sec.lab.registry.zk;

import org.dubbo.sec.lab.common.registry.ZKHelper;
import java.util.List;

/**
 * Demonstrates ZooKeeper unauthorized access:
 * - Connects without credentials
 * - Lists all Dubbo services
 * - Dumps provider/consumer/router details
 * - Shows attacker's ability to enumerate services
 * EDUCATIONAL PURPOSES ONLY.
 */
public class ZKRegistrationProbe {
    public static void main(String[] args) throws Exception {
        String zkAddr = args.length > 0 ? args[0] : "localhost:2181";

        System.out.println("=== ZooKeeper Unauthorized Access Demo ===");
        System.out.println("[*] Connecting to ZooKeeper: " + zkAddr);
        System.out.println("[*] No authentication required!");

        ZKHelper zk = new ZKHelper(zkAddr);
        zk.connect();

        // Enumerate all Dubbo services
        List<String> services = zk.listServices();
        System.out.println("\n[+] Found " + services.size() + " Dubbo services:");
        for (String svc : services) {
            if (svc.startsWith("org.") || svc.startsWith("com.")) {
                System.out.println("\n  Service: " + svc);
                zk.dumpServiceTree(svc);
            }
        }

        // Demonstrate ability to enumerate non-service paths
        System.out.println("\n[*] Config center entries also visible (no auth):");
        try {
            zk.dumpServiceTree("config");
        } catch (Exception e) {
            System.out.println("  (no config entries found)");
        }

        zk.close();
        System.out.println("\n[!] SECURITY ISSUE: ZooKeeper has no authentication enabled.");
        System.out.println("[!] Any network-accessible client can read/write ALL Dubbo service data.");
    }
}
