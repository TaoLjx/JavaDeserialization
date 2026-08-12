package com.jndilab.vuln.controller;

import com.jndilab.vuln.service.JndiLookupService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.naming.NamingException;

/**
 * Business scenario: Dynamic configuration service.
 * Fetches config values from a naming/directory service.
 */
@RestController
@RequestMapping("/api/config")
public class ConfigController {

    @Autowired
    private JndiLookupService jndiService;

    /**
     * GET /api/config/get?key=xxx
     * Pattern: Prefix concatenation — "rmi://config-server/" + key
     * The RMI protocol's trustURLCodebase=true on JDK 8u65 makes this
     * directly exploitable for remote class loading.
     */
    @GetMapping("/get")
    public String getConfig(@RequestParam String key) {
        try {
            Object result = jndiService.prefixLdap(key);
            return "Config[ldap]: " + result;
        } catch (NamingException e) {
            return "Config lookup failed: " + e.getMessage();
        }
    }

    /**
     * GET /api/config/rmi?name=xxx
     * Pattern: RMI-specific lookup.
     * JDK 8u65: trustURLCodebase=true → direct RCE via remote Reference.
     */
    @GetMapping("/rmi")
    public String getRmiConfig(@RequestParam String host,
                               @RequestParam String name) {
        try {
            Object result = new javax.naming.InitialContext()
                    .lookup("rmi://" + host + "/" + name);
            return "RMI config: " + result;
        } catch (NamingException e) {
            return "RMI lookup failed: " + e.getMessage();
        }
    }

    /**
     * GET /api/config/raw?url=xxx
     * Pattern: Full URL control, simulating "dynamic endpoint" feature.
     */
    @GetMapping("/raw")
    public String rawLookup(@RequestParam String url) {
        try {
            Object result = jndiService.direct(url);
            return "Raw result: " + result;
        } catch (NamingException e) {
            return "Raw lookup failed: " + e.getMessage();
        }
    }
}
