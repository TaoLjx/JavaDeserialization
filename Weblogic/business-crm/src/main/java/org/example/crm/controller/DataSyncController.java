package org.example.crm.controller;

import org.springframework.web.bind.annotation.*;
import java.io.*;
import java.util.Base64;

/**
 * 数据同步服务 — 模拟 Weblogic T3 协议反序列化漏洞 (CVE-2020-2555).
 *
 * 业务场景: 系统间通过序列化对象进行数据同步.
 * 后台直接使用 ObjectInputStream 反序列化接收到的数据, 导致 RCE.
 *
 * 在真实 Weblogic 环境中, 对应的入口:
 *   T3 协议端口 7001 — InboundMsgAbbrev.readObject()
 *   Coherence 集群通信 — LimitFilter + UniversalExtractor 链
 */
@RestController
@RequestMapping("/api/data")
public class DataSyncController {

    /**
     * 数据同步接口 — 接收 Base64 编码的序列化对象.
     * 模拟跨系统数据传输业务.
     */
    @PostMapping("/sync")
    public String syncData(@RequestBody String base64Data) {
        try {
            byte[] data = Base64.getDecoder().decode(base64Data);

            // 脆弱点: 反序列化不可信数据
            ByteArrayInputStream bais = new ByteArrayInputStream(data);
            ObjectInputStream ois = new ObjectInputStream(bais);
            Object obj = ois.readObject();
            ois.close();

            return "{\"status\":\"synced\",\"type\":\"" + obj.getClass().getName() + "\"}";
        } catch (Exception e) {
            System.err.println("[SYNC-ERROR] " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return "{\"error\":\"" + e.getClass().getSimpleName() + "\"}";
        }
    }

    /**
     * 远程数据导入 — 模拟从远端 Weblogic 接收序列化数据.
     */
    @PostMapping("/import")
    public String importData(@RequestBody byte[] rawData) {
        try {
            ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(rawData));
            Object obj = ois.readObject();
            ois.close();
            return "{\"imported\":\"" + obj.getClass().getName() + "\"}";
        } catch (Exception e) {
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }
}
