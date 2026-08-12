package org.dubbo.sec.lab.common.payload;

public interface GadgetChain {
    byte[] getPayload(String command) throws Exception;
    String getName();
    boolean isAvailable();
}
