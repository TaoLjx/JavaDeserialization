package org.example.crm.controller;

import org.springframework.web.bind.annotation.*;
import java.beans.XMLDecoder;
import java.io.ByteArrayInputStream;

/**
 * 报表模板引擎 — 模拟 Weblogic wls-wsat XMLDecoder 漏洞 (CVE-2017-10271).
 *
 * 业务场景: 系统管理员可以通过上传 XML 模板来定制报表.
 * 后台使用 XMLDecoder 解析模板, 导致任意代码执行.
 *
 * 在真实 Weblogic 环境中, 类似的功能可能部署在以下路径:
 *   POST /wls-wsat/CoordinatorPortType
 *   POST /_async/AsyncResponseService
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    /**
     * 报表模板上传 — 使用 XMLDecoder 解析.
     * 这个 endpoint 看起来是合法的报表定制功能, 但实际上存在反序列化漏洞.
     */
    @PostMapping(value = "/template", consumes = "application/xml")
    public String uploadTemplate(@RequestBody String xmlTemplate) {
        try {
            // 脆弱点: 使用 XMLDecoder 解析用户上传的 XML 模板
            XMLDecoder decoder = new XMLDecoder(new ByteArrayInputStream(xmlTemplate.getBytes()));
            Object template = decoder.readObject();
            decoder.close();

            return "{\"status\":\"ok\",\"template\":\"" + template.getClass().getSimpleName() + "\"}";
        } catch (Exception e) {
            return "{\"error\":\"" + e.getMessage() + "\"}";
        }
    }

    @GetMapping("/list")
    public String listReports() {
        return "[{\"name\":\"季度汇总\",\"type\":\"Excel\"},{\"name\":\"年度报告\",\"type\":\"PDF\"}]";
    }
}
