package org.dubbo.sec.lab.common.registry;

import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.CuratorFrameworkFactory;
import org.apache.curator.retry.ExponentialBackoffRetry;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;

/**
 * ZooKeeper helper for discovering and manipulating Dubbo service registrations.
 */
public class ZKHelper {
    private final CuratorFramework client;

    public ZKHelper(String zkAddress) {
        this.client = CuratorFrameworkFactory.builder()
            .connectString(zkAddress)
            .sessionTimeoutMs(30000)
            .connectionTimeoutMs(15000)
            .retryPolicy(new ExponentialBackoffRetry(1000, 3))
            .build();
    }

    public void connect() throws Exception {
        client.start();
        client.blockUntilConnected();
        System.out.println("[ZKHelper] Connected to " + client.getZookeeperClient().getCurrentConnectionString());
    }

    public void close() {
        if (client != null) {
            client.close();
        }
    }

    public List<String> discoverProviders(String serviceInterface) throws Exception {
        String path = "/dubbo/" + serviceInterface + "/providers";
        if (client.checkExists().forPath(path) == null) {
            System.out.println("[ZKHelper] No providers found at " + path);
            return new ArrayList<>();
        }

        List<String> children = client.getChildren().forPath(path);
        List<String> decoded = new ArrayList<>();
        for (String child : children) {
            decoded.add(URLDecoder.decode(child, "UTF-8"));
        }
        return decoded;
    }

    public List<String> discoverConsumers(String serviceInterface) throws Exception {
        String path = "/dubbo/" + serviceInterface + "/consumers";
        if (client.checkExists().forPath(path) == null) {
            return new ArrayList<>();
        }
        List<String> children = client.getChildren().forPath(path);
        List<String> decoded = new ArrayList<>();
        for (String child : children) {
            decoded.add(URLDecoder.decode(child, "UTF-8"));
        }
        return decoded;
    }

    public void registerProvider(String serviceInterface, String providerUrl) throws Exception {
        String path = "/dubbo/" + serviceInterface + "/providers/" +
            java.net.URLEncoder.encode(providerUrl, "UTF-8");
        client.create().creatingParentsIfNeeded().forPath(path, providerUrl.getBytes());
        System.out.println("[ZKHelper] Registered rogue provider: " + path);
    }

    public void deleteProvider(String serviceInterface, String child) throws Exception {
        String path = "/dubbo/" + serviceInterface + "/providers/" + child;
        client.delete().forPath(path);
        System.out.println("[ZKHelper] Deleted provider: " + path);
    }

    public void registerRouteRule(String serviceInterface, String ruleContent) throws Exception {
        String encoded = java.net.URLEncoder.encode(ruleContent, "UTF-8");
        String path = "/dubbo/" + serviceInterface + "/routers/" + encoded;
        client.create().creatingParentsIfNeeded().forPath(path, ruleContent.getBytes());
        System.out.println("[ZKHelper] Registered route rule: " + path);
    }

    public List<String> listServices() throws Exception {
        String path = "/dubbo";
        if (client.checkExists().forPath(path) == null) {
            return new ArrayList<>();
        }
        return client.getChildren().forPath(path);
    }

    public void dumpServiceTree(String serviceInterface) throws Exception {
        String base = "/dubbo/" + serviceInterface;
        System.out.println("=== Service: " + serviceInterface + " ===");

        String[] subPaths = {"/providers", "/consumers", "/routers", "/configurators"};
        for (String sub : subPaths) {
            String path = base + sub;
            if (client.checkExists().forPath(path) != null) {
                List<String> children = client.getChildren().forPath(path);
                System.out.println("  " + sub + " (" + children.size() + "):");
                for (String child : children) {
                    try {
                        System.out.println("    - " + URLDecoder.decode(child, "UTF-8"));
                    } catch (Exception e) {
                        System.out.println("    - " + child);
                    }
                }
            } else {
                System.out.println("  " + sub + ": (empty)");
            }
        }
    }
}
