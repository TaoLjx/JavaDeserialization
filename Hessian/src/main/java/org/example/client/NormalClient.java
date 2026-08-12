package org.example.client;

import com.caucho.hessian.client.HessianProxyFactory;
import org.example.common.Order;
import org.example.service.IOrderService;

import java.math.BigDecimal;
import java.net.MalformedURLException;
import java.util.*;

/**
 * 正常业务客户端 —— 演示合法的 Hessian RPC 调用
 *
 * 该客户端展示了在生产环境中，合法的微服务消费者如何通过
 * Hessian 代理（HessianProxyFactory）调用远程订单服务。
 *
 * 运行方式: 先启动 HessianServer，再运行本类
 */
public class NormalClient {

    public static void main(String[] args) throws MalformedURLException {
        String serverUrl = System.getProperty("hessian.url", "http://localhost:8080/hessian/order");

        HessianProxyFactory factory = new HessianProxyFactory();
        IOrderService orderService = (IOrderService) factory.create(IOrderService.class, serverUrl);

        System.out.println("============================================");
        System.out.println("  正常业务客户端 —— Hessian RPC 调用演示");
        System.out.println("  目标服务器: " + serverUrl);
        System.out.println("============================================\n");

        // 1. 健康检查
        System.out.println(">>> [1] 健康检查");
        String pong = orderService.ping();
        System.out.println("    响应: " + pong + "\n");

        // 2. 创建订单
        System.out.println(">>> [2] 创建订单");
        Order order = buildSampleOrder();
        Order created = orderService.createOrder(order);
        System.out.println("    响应: " + created + "\n");

        // 3. 查询订单
        System.out.println(">>> [3] 查询订单");
        Order fetched = orderService.getOrder(created.getOrderId());
        System.out.println("    响应: " + fetched + "\n");

        // 4. 查询用户订单列表
        System.out.println(">>> [4] 查询用户订单列表");
        List<Order> userOrders = orderService.getOrdersByUser("U10086");
        System.out.println("    用户 U10086 共有 " + userOrders.size() + " 个订单\n");

        // 5. 更新订单状态
        System.out.println(">>> [5] 更新订单状态");
        boolean updated = orderService.updateOrderStatus(created.getOrderId(), "PAID");
        System.out.println("    更新结果: " + updated + "\n");

        // 6. 正常数据迁移（非攻击）
        System.out.println(">>> [6] 数据迁移（正常调用）");
        Map<String, Object> data = new HashMap<>();
        data.put("source", "legacy_system_v2");
        data.put("table", "t_orders_2020");
        data.put("record_count", 15000);
        data.put("batch_id", UUID.randomUUID().toString());
        String result = orderService.migrateData(data);
        System.out.println("    响应: " + result);

        System.out.println("\n============================================");
        System.out.println("  正常业务演示完成");
        System.out.println("============================================");
    }

    private static Order buildSampleOrder() {
        Order.OrderItem item1 = new Order.OrderItem("P001", "机械键盘 Cherry MX 红轴", 1, new BigDecimal("399.00"));
        Order.OrderItem item2 = new Order.OrderItem("P002", "无线鼠标 Logitech MX Master 3", 2, new BigDecimal("699.00"));
        List<Order.OrderItem> items = Arrays.asList(item1, item2);

        return new Order(
                null,           // 服务端自动生成
                "U10086",
                "张三",
                items,
                new BigDecimal("1797.00"),
                "北京市朝阳区建国路88号 SOHO现代城A座15层",
                "13800138000"
        );
    }
}
