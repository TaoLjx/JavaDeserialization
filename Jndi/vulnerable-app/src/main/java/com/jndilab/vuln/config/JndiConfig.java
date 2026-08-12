package com.jndilab.vuln.config;

import org.springframework.context.annotation.Configuration;
import javax.annotation.PostConstruct;

@Configuration
public class JndiConfig {

    @PostConstruct
    public void init() {
        // JDK 8u65 default behavior:
        //   com.sun.jndi.rmi.object.trustURLCodebase = true  (vulnerable)
        //   com.sun.jndi.ldap.object.trustURLCodebase = false (safe)
        //
        // Uncomment to enable LDAP remote class loading (one more attack surface):
        // System.setProperty("com.sun.jndi.ldap.object.trustURLCodebase", "true");

        System.out.println("========================================");
        System.out.println("  JNDI Injection Lab - Vulnerable App");
        System.out.println("  JDK: " + System.getProperty("java.version"));
        System.out.println("  RMI  trustURLCodebase: " +
                System.getProperty("com.sun.jndi.rmi.object.trustURLCodebase", "true (default)"));
        System.out.println("  LDAP trustURLCodebase: " +
                System.getProperty("com.sun.jndi.ldap.object.trustURLCodebase", "false (default)"));
        System.out.println("========================================");
    }
}
