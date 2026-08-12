package org.dubbo.sec.lab.governance.test;

import org.dubbo.sec.lab.common.registry.ZKHelper;
import java.util.List;

/**
 * Orchestrates the governance abuse scenario:
 * 1. Generic invocation abuse
 * 2. Service discovery poisoning
 * 3. Route rule injection
 * EDUCATIONAL PURPOSES ONLY.
 */
public class GovernanceAbuseScenarioRunner {
    public static void main(String[] args) throws Exception {
        String zkAddr = args.length > 0 ? args[0] : "localhost:2181";

        System.out.println("==============================================");
        System.out.println("  SERVICE GOVERNANCE ABUSE SCENARIO");
        System.out.println("  Dubbo Service Governance Security Issues");
        System.out.println("==============================================\n");

        ZKHelper zk = new ZKHelper(zkAddr);
        zk.connect();

        // Phase 1: Enumerate services
        System.out.println("--- Phase 1: Service Enumeration ---");
        List<String> services = zk.listServices();
        System.out.println("[+] Discovered " + services.size() + " service entries");
        for (String svc : services) {
            System.out.println("    " + svc);
        }

        // Phase 2: Generic invocation summary
        System.out.println("\n--- Phase 2: Generic Invocation ---");
        System.out.println("[!] Dubbo's GenericService allows invoking ANY service method");
        System.out.println("[!] without compile-time dependency on the interface.");
        System.out.println("[!] No authentication is required.");
        System.out.println("[!] This means any consumer in the network can call:");
        System.out.println("[!]   - Internal admin services");
        System.out.println("[!]   - Database query services");
        System.out.println("[!]   - Payment/transaction services");

        // Phase 3: Discovery poisoning
        System.out.println("\n--- Phase 3: Service Discovery Poisoning ---");
        System.out.println("[!] Attacker registers fake provider in ZooKeeper:");
        String rogueUrl = "dubbo://evil.attacker.com:9999/"
            + "org.dubbo.sec.lab.common.api.GreetingService"
            + "?application=evil&side=provider&timestamp=" + System.currentTimeMillis();
        System.out.println("    " + rogueUrl);
        System.out.println("[!] Consumer queries ZK -> receives rogue provider -> connects to attacker");
        System.out.println("[!] Attacker can exploit consumer's deserialization or exfiltrate data");

        // Phase 4: Route injection
        System.out.println("\n--- Phase 4: Route Rule Injection ---");
        System.out.println("[!] Attacker writes condition route to ZooKeeper:");
        System.out.println("[!]   condition:// => host=evil.attacker.com");
        System.out.println("[!] All consumer traffic for that service is redirected to attacker");
        System.out.println("[!] This is a persistent attack - rules survive provider restarts");

        zk.close();

        // Summary
        System.out.println("\n--- Governance Security Summary ---");
        System.out.println("1. Generic Invocation (no auth)");
        System.out.println("   - Any consumer can call any service via GenericService");
        System.out.println("   - No interface JAR needed on consumer classpath");
        System.out.println("   - Mitigation: Custom Filter to check invocation permissions\n");

        System.out.println("2. Service Discovery Poisoning");
        System.out.println("   - Attacker registers fake provider in unauthenticated ZK/Nacos");
        System.out.println("   - Consumers redirected to attacker-controlled endpoints");
        System.out.println("   - Mitigation: Enable registry authentication\n");

        System.out.println("3. Route Rule Injection");
        System.out.println("   - Condition/mesh routes redirect or drop consumer traffic");
        System.out.println("   - Persisted in ZK, survive restarts");
        System.out.println("   - Mitigation: Restrict ZK write access, validate rules server-side\n");

        System.out.println("4. Defense-in-Depth Recommendations:");
        System.out.println("   - Enable Dubbo token authentication between consumer and provider");
        System.out.println("   - Enable ZooKeeper SASL/Digest authentication");
        System.out.println("   - Use network segmentation to restrict registry access");
        System.out.println("   - Implement custom InvocationFilter for authorization");
        System.out.println("   - Monitor ZK for unauthorized provider registrations");
    }
}
