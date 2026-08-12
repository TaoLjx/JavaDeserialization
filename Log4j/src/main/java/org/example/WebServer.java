package org.example;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.example.model.Order;

import java.io.*;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.util.*;

/**
 * 电商订单系统的 Web 服务层 — 典型的 B2C 电商平台订单处理 API
 */
public class WebServer {
    private static final Logger LOG = LogManager.getLogger(WebServer.class);
    private static final Logger ORDER_LOG = LogManager.getLogger("order");

    private final HttpServer server;
    private final Map<String, Order> orderStore = new HashMap<>();

    public WebServer(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        setupRoutes();
        server.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(10));
    }

    private void setupRoutes() {
        server.createContext("/api/order", this::handleOrder);
        server.createContext("/api/login", this::handleLogin);
        server.createContext("/api/search", this::handleSearch);
        server.createContext("/api/health", this::handleHealth);
    }

    /**
     * POST /api/order   — 提交新订单
     * 业务需求: 记录完整订单信息用于审计合规、异常排查、业务分析
     */
    private void handleOrder(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }

        String body = readBody(exchange);
        LOG.info("=== 收到新订单请求 ===");
        // 直接记录原始 JSON — 包含所有用户可控字段
        LOG.info("订单数据: {}", body);

        Order order = parseOrder(body);
        order.setOrderId(UUID.randomUUID().toString().substring(0, 8));
        orderStore.put(order.getOrderId(), order);

        ORDER_LOG.info("订单创建成功: {}", order);

        LOG.info("订单 {} 已入库, 金额: {}", order.getOrderId(), order.getTotalAmount());

        String resp = String.format("{\"status\":\"ok\",\"orderId\":\"%s\"}", order.getOrderId());
        sendResponse(exchange, 200, resp);
    }

    /**
     * POST /api/login   — 用户登录
     * 业务需求: 记录登录尝试用于安全审计和用户支持
     */
    private void handleLogin(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }

        String body = readBody(exchange);
        String username = extractJsonField(body, "username");

        LOG.info("用户登录尝试: username={}", username);

        if (username != null && !username.isEmpty()) {
            sendResponse(exchange, 401, "{\"status\":\"fail\",\"reason\":\"bad credentials\"}");
            LOG.warn("登录失败: 用户名不存在或密码错误 (username={})", username);
        } else {
            sendResponse(exchange, 400, "{\"status\":\"fail\",\"reason\":\"missing username\"}");
        }
    }

    /**
     * GET /api/search?q=...   — 商品搜索
     * 业务需求: 记录搜索词用于热门搜索分析和个性化推荐
     */
    private void handleSearch(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        String q = "";
        if (query != null) {
            for (String param : query.split("&")) {
                String[] kv = param.split("=", 2);
                if (kv.length == 2 && "q".equals(kv[0])) {
                    q = URLDecoder.decode(kv[1], "UTF-8");
                }
            }
        }

        LOG.info("商品搜索: keyword={}", q);

        sendResponse(exchange, 200, "{\"results\":[],\"keyword\":\"" + q + "\"}");
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        sendResponse(exchange, 200, "{\"status\":\"UP\",\"orders\":" + orderStore.size() + "}");
    }

    // ========== 辅助方法 ==========

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toString("UTF-8");
        }
    }

    private void sendResponse(HttpExchange exchange, int code, String body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        byte[] bytes = body.getBytes("UTF-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String extractJsonField(String json, String field) {
        String key = "\"" + field + "\"";
        int ki = json.indexOf(key);
        if (ki < 0) return null;
        int vi = json.indexOf(":", ki + key.length());
        if (vi < 0) return null;
        int start = json.indexOf("\"", vi + 1);
        if (start < 0) return null;
        int end = json.indexOf("\"", start + 1);
        if (end < 0) return null;
        return json.substring(start + 1, end);
    }

    private Order parseOrder(String json) {
        String customerName = extractJsonField(json, "customerName");
        String phone = extractJsonField(json, "phone");
        String address = extractJsonField(json, "address");
        String notes = extractJsonField(json, "notes");

        List<Order.OrderItem> items = new ArrayList<>();
        int itemsIdx = json.indexOf("\"items\"");
        if (itemsIdx > 0) {
            int arrStart = json.indexOf("[", itemsIdx);
            int arrEnd = json.lastIndexOf("]");
            if (arrStart > 0 && arrEnd > arrStart) {
                String itemsJson = json.substring(arrStart + 1, arrEnd);
                for (String itemStr : itemsJson.split("\\},\\{")) {
                    String productName = extractJsonField(itemStr, "productName");
                    String qtyStr = extractJsonStrValue(itemStr, "quantity");
                    String priceStr = extractJsonStrValue(itemStr, "unitPrice");
                    int qty = parseIntSafe(qtyStr, 1);
                    BigDecimal price = parseBigDecimalSafe(priceStr);
                    items.add(new Order.OrderItem(
                            productName != null ? productName : "未知商品", qty, price));
                }
            }
        }

        return new Order(null,
                customerName != null ? customerName : "匿名用户",
                phone != null ? phone : "",
                address != null ? address : "",
                items,
                notes != null ? notes : "");
    }

    private String extractJsonStrValue(String json, String field) {
        String key = "\"" + field + "\"";
        int ki = json.indexOf(key);
        if (ki < 0) return null;
        int vi = json.indexOf(":", ki + key.length());
        if (vi < 0) return null;
        int end = json.indexOf(",", vi + 1);
        if (end < 0) end = json.indexOf("}", vi + 1);
        if (end < 0) return null;
        return json.substring(vi + 1, end).trim().replace("\"", "");
    }

    private int parseIntSafe(String s, int def) {
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }

    private BigDecimal parseBigDecimalSafe(String s) {
        try { return new BigDecimal(s); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    public void start() {
        server.start();
        LOG.info("=== 电商订单服务已启动: http://localhost:{} ===", server.getAddress().getPort());
    }

    public void stop() {
        server.stop(0);
    }
}
