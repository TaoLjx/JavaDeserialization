package org.dubbo.sec.lab.protocol.test;

/**
 * Orchestrates the protocol security scenario:
 * 1. Telnet unauthorized access
 * 2. Admin default credentials
 * 3. No default auth/TLS summary
 * EDUCATIONAL PURPOSES ONLY.
 */
public class ProtocolSecurityScenarioRunner {
    public static void main(String[] args) {
        System.out.println("==============================================");
        System.out.println("  PROTOCOL SECURITY SCENARIO");
        System.out.println("  Dubbo Protocol & Network Security Issues");
        System.out.println("==============================================\n");

        System.out.println("--- Protocol Security Issues ---\n");

        System.out.println("1. No Default Authentication");
        System.out.println("   - Dubbo has ZERO built-in auth between consumer and provider");
        System.out.println("   - Any network entity that can reach the Dubbo port can invoke services");
        System.out.println("   - No token, certificate, or credential mechanism by default");
        System.out.println("   - Mitigation: Use dubbo.security.token or custom AuthFilter\n");

        System.out.println("2. No Default TLS/Encryption");
        System.out.println("   - All Dubbo communication is PLAINTEXT by default");
        System.out.println("   - Method names, parameters, return values all visible to sniffers");
        System.out.println("   - Sensitive data (PII, credentials in params) transmitted in clear");
        System.out.println("   - Mitigation: Enable Dubbo SSL/TLS (dubbo.protocol.ssl-enabled=true)\n");

        System.out.println("3. Telnet Command Interface (port 2222)");
        System.out.println("   - Exposes administrative operations without authentication");
        System.out.println("   - Commands: ls (list services), invoke (call methods), status, shutdown");
        System.out.println("   - 'shutdown' can DoS the entire server remotely");
        System.out.println("   - Mitigation: Disable telnet (dubbo.protocol.telnet=none) or firewall the port\n");

        System.out.println("4. Dubbo Admin Default Credentials");
        System.out.println("   - Default: root/root, guest/guest");
        System.out.println("   - Admin allows: service routing, weight adjustment, service disable");
        System.out.println("   - Attacker with admin access can disrupt all services");
        System.out.println("   - Mitigation: Change default passwords, enable auth on admin\n");

        System.out.println("5. Attack Surface Summary");
        System.out.println("   Port 20880 (Dubbo)   - Unauthenticated RPC invocation");
        System.out.println("   Port 2222  (Telnet)  - Unauthenticated admin commands");
        System.out.println("   Port 38080 (Admin)   - Default credentials");
        System.out.println("   Port 8080  (HTTP)    - HTTP protocol (may have deser vulns)");
        System.out.println("   Port 2181  (ZK)      - Registry access (may be unauthenticated)\n");

        System.out.println("--- Production Hardening Checklist ---");
        System.out.println("[ ] Enable Dubbo token authentication");
        System.out.println("[ ] Enable Dubbo TLS encryption");
        System.out.println("[ ] Disable or firewall Telnet port 2222");
        System.out.println("[ ] Change Dubbo Admin default passwords");
        System.out.println("[ ] Enable ZooKeeper SASL/Digest authentication");
        System.out.println("[ ] Use network ACLs to restrict Dubbo ports");
        System.out.println("[ ] Upgrade Dubbo to latest patched version");
    }
}
