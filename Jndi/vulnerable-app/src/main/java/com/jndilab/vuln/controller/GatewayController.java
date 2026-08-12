package com.jndilab.vuln.controller;

import com.jndilab.vuln.service.JndiLookupService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.naming.NamingException;

/**
 * Business scenario: API Gateway / Service Mesh routing.
 * Routes requests to backend services discovered via JNDI naming service.
 *
 * Real-world analogue: API gateways that resolve backend endpoints
 * from a directory/naming service (service discovery via LDAP/RMI).
 */
@RestController
@RequestMapping("/api/gateway")
public class GatewayController {

    @Autowired
    private JndiLookupService jndiService;

    /**
     * GET /api/gateway/route?service=xxx
     * Pattern: Service name concatenation.
     * The gateway looks up "rmi://registry/" + service to find the backend.
     */
    @GetMapping("/route")
    public String route(@RequestParam String service) {
        try {
            Object endpoint = new javax.naming.InitialContext()
                    .lookup("rmi://service-registry/" + service);
            return "Routed to: " + endpoint;
        } catch (NamingException e) {
            return "Service discovery failed: " + e.getMessage();
        }
    }

    /**
     * GET /api/gateway/dns?domain=xxx
     * Pattern: DNS lookup via JNDI — useful for OOB detection.
     */
    @GetMapping("/dns")
    public String dnsResolve(@RequestParam String domain) {
        try {
            Object result = jndiService.dns(domain);
            return "DNS: " + result;
        } catch (NamingException e) {
            return "DNS lookup failed: " + e.getMessage();
        }
    }

    /**
     * GET /api/gateway/discover?url=xxx
     * Pattern: Full URL for "dynamic service discovery."
     */
    @GetMapping("/discover")
    public String discover(@RequestParam String url) {
        try {
            Object svc = jndiService.direct(url);
            return "Discovered: " + svc;
        } catch (NamingException e) {
            return "Discovery failed: " + e.getMessage();
        }
    }
}
