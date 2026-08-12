package org.example.service;

import org.example.common.Order;

import java.util.List;
import java.util.Map;

/**
 * 订单服务接口 —— Hessian RPC 暴露的 API 契约
 *
 * 生产背景：
 *   在微服务架构中，订单服务通过 Hessian 协议对外暴露 RPC 接口，
 *   支撑 Web 前端、移动 App、第三方合作伙伴等多渠道调用。
 *   Hessian 因其轻量、跨语言支持被 Dubbo、Spring 等框架广泛采用。
 */
public interface IOrderService {

    /**
     * 创建新订单 —— 核心业务流程
     */
    Order createOrder(Order order);

    /**
     * 根据订单号查询订单
     */
    Order getOrder(String orderId);

    /**
     * 查询用户所有订单
     */
    List<Order> getOrdersByUser(String userId);

    /**
     * 更新订单状态 —— 订单生命周期流转
     */
    boolean updateOrderStatus(String orderId, String newStatus);

    /**
     * 批量数据迁移 / 导入 —— 接受灵活的数据结构
     *
     * 漏洞关键点：
     *   该接口接受 Map<String, Object> 作为参数，设计初衷是满足
     *   不同数据源的灵活导入需求（如从旧系统迁移、第三方平台对接）。
     *   在生产环境中，此类"万能接口"非常常见 —— 为了通用性而牺牲了类型安全。
     *
     *   由于参数类型是 Object，Hessian 反序列化时不会做任何类型检查，
     *   攻击者可将精心构造的 gadget chain 嵌入 Map 中传入，
     *   在反序列化阶段触发恶意代码执行。
     */
    String migrateData(Map<String, Object> data);

    /**
     * 服务健康检查
     */
    String ping();
}
