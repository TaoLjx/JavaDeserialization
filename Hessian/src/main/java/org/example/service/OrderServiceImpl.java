package org.example.service;

import org.example.common.Order;
import org.example.common.OrderStatus;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 订单服务实现 —— 模拟真实业务逻辑
 *
 * 使用内存存储模拟数据库操作，聚焦于 Hessian RPC 通信流程。
 */
public class OrderServiceImpl implements IOrderService {

    // 模拟数据库表
    private final Map<String, Order> orderStore = new ConcurrentHashMap<>();

    @Override
    public Order createOrder(Order order) {
        if (order.getOrderId() == null || order.getOrderId().isEmpty()) {
            order.setOrderId("ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 4));
        }
        order.setCreateTime(new Date());
        order.setUpdateTime(new Date());
        if (order.getStatus() == null) {
            order.setStatus(OrderStatus.PENDING_PAYMENT);
        }
        orderStore.put(order.getOrderId(), order);
        System.out.println("[OrderService] 订单创建成功: " + order.getOrderId() + " | 用户: " + order.getUserName() + " | 金额: " + order.getTotalAmount());
        return order;
    }

    @Override
    public Order getOrder(String orderId) {
        Order order = orderStore.get(orderId);
        if (order != null) {
            System.out.println("[OrderService] 查询订单: " + orderId);
        } else {
            System.out.println("[OrderService] 订单不存在: " + orderId);
        }
        return order;
    }

    @Override
    public List<Order> getOrdersByUser(String userId) {
        System.out.println("[OrderService] 查询用户订单: " + userId);
        return orderStore.values().stream()
                .filter(o -> userId.equals(o.getUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public boolean updateOrderStatus(String orderId, String newStatus) {
        Order order = orderStore.get(orderId);
        if (order == null) {
            System.out.println("[OrderService] 更新状态失败，订单不存在: " + orderId);
            return false;
        }
        try {
            OrderStatus status = OrderStatus.valueOf(newStatus.toUpperCase());
            order.setStatus(status);
            order.setUpdateTime(new Date());
            System.out.println("[OrderService] 订单状态更新: " + orderId + " -> " + status.getDescription());
            return true;
        } catch (IllegalArgumentException e) {
            System.out.println("[OrderService] 无效的状态值: " + newStatus);
            return false;
        }
    }

    /**
     * 数据迁移接口 —— 漏洞所在
     *
     * 该方法接受 Map<String, Object>，设计初衷是支持灵活的数据导入。
     * 由于参数是泛型 Object，Hessian 在反序列化阶段不会进行类型白名单校验，
     * 攻击者可以将 Rome gadget chain 作为 Map 的值传入。
     *
     * 漏洞触发时序：
     *   1. HessianInput 反序列化 Map 参数
     *   2. MapDeserializer 调用 map.put(key, value)
     *   3. 如果 key 是精心构造的 EqualsBean，hashCode() 触发链式调用
     *   4. 最终导致 RCE（Runtime.exec / TemplatesImpl 字节码加载）
     *   5. 本方法体根本不会被执行 —— 漏洞在反序列化阶段即触发
     */
    @Override
    public String migrateData(Map<String, Object> data) {
        System.out.println("[OrderService] 收到数据迁移请求, 字段数: " + (data != null ? data.size() : 0));
        // 注意：如果 data 中包含恶意 gadget chain，上面的日志行本身就不会被执行
        // 漏洞在 Hessian 反序列化 Map 参数时就已触发（HashMap.put → hashCode → RCE）
        return "迁移成功，处理 " + (data != null ? data.size() : 0) + " 条记录";
    }

    @Override
    public String ping() {
        return "OK - " + new Date();
    }
}
