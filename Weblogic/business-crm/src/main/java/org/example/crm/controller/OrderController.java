package org.example.crm.controller;

import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> orders = new ArrayList<>();
        orders.add(createOrder(1001L, "张三", "服务器采购", 128000.00, "已完成"));
        orders.add(createOrder(1002L, "李四", "软件授权", 45000.00, "处理中"));
        orders.add(createOrder(1003L, "王五", "IT咨询", 28000.00, "待审批"));
        return orders;
    }

    @GetMapping("/{id}")
    public Map<String, Object> get(@PathVariable Long id) {
        return createOrder(id, "客户" + id, "订单" + id, 10000.0, "处理中");
    }

    private Map<String, Object> createOrder(Long id, String customer, String desc, Double amount, String status) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id); m.put("customer", customer); m.put("description", desc);
        m.put("amount", amount); m.put("status", status); m.put("createdAt", new Date().toString());
        return m;
    }
}
