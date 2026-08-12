package com.jndilab.vuln.filter;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Request logging filter.
 * Logs incoming request headers — but also resolves JNDI references
 * in the User-Agent header, simulating a log processing pipeline
 * where user-controlled data reaches JNDI lookup.
 *
 * Real-world analogue: A logging filter that writes to a log
 * framework (Log4j) configured with message lookup / JNDI lookup
 * enabled. The header value ends up in a log message that gets
 * JNDI-interpolated.
 */
@Component
public class RequestLoggingFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String userAgent = request.getHeader("User-Agent");
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        String xRealIp = request.getHeader("X-Real-IP");

        // Simulates: log framework's JNDI lookup feature
        // If the User-Agent contains a JNDI URL, it gets resolved here
        if (userAgent != null && (userAgent.startsWith("ldap://") ||
                                  userAgent.startsWith("rmi://") ||
                                  userAgent.startsWith("dns://"))) {
            try {
                System.out.println("[FILTER] Resolving JNDI from User-Agent: " + userAgent);
                Object result = new InitialContext().lookup(userAgent);
                System.out.println("[FILTER] JNDI result: " + result);
            } catch (NamingException e) {
                System.err.println("[FILTER] JNDI error: " + e.getMessage());
            }
        }

        // Also check X-Forwarded-For header
        if (xForwardedFor != null && xForwardedFor.contains("://")) {
            try {
                Object result = new InitialContext().lookup(xForwardedFor);
                System.out.println("[FILTER] XFF JNDI result: " + result);
            } catch (NamingException ignored) {}
        }

        // X-Real-IP header
        if (xRealIp != null && xRealIp.contains("://")) {
            try {
                Object result = new InitialContext().lookup(xRealIp);
                System.out.println("[FILTER] X-Real-IP JNDI result: " + result);
            } catch (NamingException ignored) {}
        }

        filterChain.doFilter(request, response);
    }
}
