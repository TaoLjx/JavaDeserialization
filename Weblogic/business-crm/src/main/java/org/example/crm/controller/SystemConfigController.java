package org.example.crm.controller;

import org.springframework.web.bind.annotation.*;
import javax.naming.*;
import java.util.Hashtable;

/**
 * 系统配置管理 — 模拟 Weblogic ForeignOpaqueReference JNDI 注入 (CVE-2023-21839).
 *
 * 业务场景: 系统管理员配置远程资源 (如 LDAP 认证、远程 EJB).
 * 后台使用用户提供的 URL 进行 JNDI 查找, 导致 RCE.
 *
 * 在真实 Weblogic 环境中, 对应的入口:
 *   T3/IIOP 消息 -> ForeignOpaqueReference.getReferent() -> ctx.lookup()
 */
@RestController
@RequestMapping("/api/system")
public class SystemConfigController {

    /**
     * LDAP 连接测试 — 业务功能是测试 LDAP 服务器连接.
     * 管理员输入 LDAP URL, 系统尝试连接.
     * 但此功能没有校验 URL 合法性, 可以被利用进行 JNDI 注入.
     */
    @PostMapping("/test-ldap")
    public String testLdapConnection(@RequestBody String payload) {
        // 从请求中提取 LDAP URL
        // payload 格式: {"url": "ldap://..."}
        String url = extractUrl(payload);
        if (url == null || url.isEmpty()) {
            return "{\"error\":\"Missing URL\"}";
        }

        try {
            Hashtable<String, String> env = new Hashtable<>();
            env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
            env.put(Context.PROVIDER_URL, url);

            // 脆弱点: 用户可控的 JNDI URL
            InitialContext ctx = new InitialContext(env);
            Object result = ctx.lookup(url);
            ctx.close();

            return "{\"status\":\"connected\",\"result\":\"" + result.getClass().getName() + "\"}";
        } catch (Exception e) {
            System.err.println("[LDAP-EXPLOIT] " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }

    /**
     * 远程配置同步 — 下载远程配置文件.
     * 模拟通过 JNDI 从远程加载资源配置.
     */
    @GetMapping("/remote-config")
    public String loadRemoteConfig(@RequestParam String url) {
        try {
            Hashtable<String, String> env = new Hashtable<>();
            env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
            env.put(Context.PROVIDER_URL, url);

            // 脆弱点: URL 来自 GET 参数, 完全可控
            InitialContext ctx = new InitialContext(env);
            Object config = ctx.lookup(url);
            ctx.close();

            return "{\"config\":\"loaded\",\"type\":\"" + config.getClass().getName() + "\"}";
        } catch (Exception e) {
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }

    private String extractUrl(String json) {
        // 简单提取 JSON 中的 url 字段
        int start = json.indexOf("\"url\"");
        if (start < 0) return json.trim();
        start = json.indexOf("\"", start + 5) + 1;
        int end = json.indexOf("\"", start);
        if (start > 0 && end > start) {
            return json.substring(start, end);
        }
        return json.trim();
    }
}
