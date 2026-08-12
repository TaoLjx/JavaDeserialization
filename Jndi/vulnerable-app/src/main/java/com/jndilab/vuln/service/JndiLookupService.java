package com.jndilab.vuln.service;

import org.springframework.stereotype.Service;
import javax.naming.*;
import javax.naming.directory.InitialDirContext;
import java.util.Hashtable;

/**
 * Core JNDI service — intentionally exposes every common
 * JNDI lookup pattern found in real-world codebases.
 */
@Service
public class JndiLookupService {

    // Pattern 1: Direct — full URL from caller
    public Object direct(String url) throws NamingException {
        return new InitialContext().lookup(url);
    }

    // Pattern 2: Prefix concatenation — e.g. "ldap://dir/" + userParam
    public Object prefixLdap(String suffix) throws NamingException {
        return new InitialContext().lookup("ldap://directory/" + suffix);
    }

    // Pattern 3: Suffix concatenation — e.g. userParam + "/o=corp"
    public Object suffixLookup(String prefix) throws NamingException {
        return new InitialContext().lookup(prefix + "/o=example");
    }

    // Pattern 4: Protocol + host from caller
    public Object protocolLookup(String protocol, String host) throws NamingException {
        return new InitialContext().lookup(protocol + "://" + host);
    }

    // Pattern 5: CompositeName
    public Object nameLookup(String nameStr) throws NamingException {
        Name name = new CompositeName(nameStr);
        return new InitialContext().lookup(name);
    }

    // Pattern 6: Two-step context lookup
    public Object contextStep(String base, String entry) throws NamingException {
        Context ctx = new InitialContext();
        Context sub = (Context) ctx.lookup(base);
        return sub.lookup(entry);
    }

    // Pattern 7: DirContext.search
    public Object search(String base, String filter) throws NamingException {
        return new InitialDirContext().search(base, filter, null);
    }

    // Pattern 8: DNS
    public Object dns(String domain) throws NamingException {
        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        env.put(Context.PROVIDER_URL, "dns://8.8.8.8");
        return new InitialDirContext(env).lookup(domain);
    }
}
