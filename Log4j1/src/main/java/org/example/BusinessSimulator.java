package org.example;

import org.apache.log4j.Logger;
import org.apache.log4j.PropertyConfigurator;

import java.net.URL;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 业务模拟器 — 模拟一个正常运行的电商平台，持续产生真实业务日志。
 *
 * 产生的日志经由 SocketAppender 发送到集中式日志收集服务器
 * (即 VulnerableServer 监听的 TCP :4560)，同时也会输出到控制台。
 *
 * 这个类展示了 Log4j SocketAppender 的正常业务用途，
 * 与 ExploitClient 的攻击行为形成对照。
 */
public class BusinessSimulator {

    private static final Logger LOG = Logger.getLogger(BusinessSimulator.class);
    private static final Random RNG = new Random();

    public static void main(String[] args) throws Exception {
        // 显式加载客户端 Log4j 配置（含 SocketAppender）
        URL configUrl = BusinessSimulator.class.getClassLoader()
                .getResource("log4j-client.properties");
        if (configUrl != null) {
            PropertyConfigurator.configure(configUrl);
        }

        System.out.println("╔══════════════════════════════════════════════════════╗");
        System.out.println("║           电商平台业务模拟器                           ║");
        System.out.println("║  日志输出: Console + SocketAppender → :4560          ║");
        System.out.println("║  模拟模块: 用户/商品/订单/支付/物流/运营/系统           ║");
        System.out.println("╚══════════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("请确保先启动 VulnerableServer，再启动本模拟器。");

        OrderService svc = new OrderService();
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(4);

        // ── 用户活动：登录 + 注册 (每 2-4 秒) ──
        scheduler.scheduleWithFixedDelay(() -> {
            String user = svc.randomUser();
            if (RNG.nextDouble() < 0.15) {
                svc.userRegister("newuser_" + System.currentTimeMillis() % 10000,
                        svc.randomPhone());
            } else {
                svc.userLogin(user, svc.randomIp());
            }
        }, 0, 2 + RNG.nextInt(3), TimeUnit.SECONDS);

        // ── 商品浏览与搜索 (每 3-6 秒) ──
        scheduler.scheduleWithFixedDelay(() -> {
            if (RNG.nextBoolean()) {
                svc.productSearch(
                        new String[]{"手机", "耳机", "电脑", "平板", "手表"}[RNG.nextInt(5)],
                        RNG.nextInt(200));
            } else {
                svc.productView(svc.randomProduct(), svc.randomUser());
            }
        }, 1, 3 + RNG.nextInt(4), TimeUnit.SECONDS);

        // ── 核心交易链路：下单 → 支付 → 发货 (每 3-8 秒) ──
        scheduler.scheduleWithFixedDelay(() -> {
            String user = svc.randomUser();
            String orderId = svc.createOrder(user);
            if (orderId != null) {
                double amount = 99 + RNG.nextDouble() * 5000;
                boolean paid = svc.processPayment(orderId, amount, svc.randomPayMethod());
                if (paid) {
                    svc.shipOrder(orderId);
                } else if (RNG.nextDouble() < 0.5) {
                    // 支付失败后偶尔发起退款
                    svc.refundOrder(orderId, amount,
                            RNG.nextBoolean() ? "用户取消" : "支付超时");
                }
            }
        }, 2, 3 + RNG.nextInt(6), TimeUnit.SECONDS);

        // ── 运营统计 (每 15-20 秒) ──
        scheduler.scheduleWithFixedDelay(svc::dashboardQuery,
                5, 15 + RNG.nextInt(6), TimeUnit.SECONDS);

        // ── 系统监控：慢查询 (每 10-25 秒) ──
        scheduler.scheduleWithFixedDelay(() -> {
            String[] queries = {
                    "SELECT o.* FROM orders o WHERE o.user_id=? AND o.status IN ('CREATED','PAID','SHIPPED') ORDER BY o.created_at DESC LIMIT 50",
                    "SELECT COUNT(*), SUM(amount) FROM payments WHERE created_at > DATE_SUB(NOW(), INTERVAL 1 DAY) GROUP BY channel",
                    "SELECT p.*, i.stock FROM products p LEFT JOIN inventory i ON p.id=i.product_id WHERE p.category=? AND p.status='ONLINE'",
            };
            svc.slowQueryDetected(queries[RNG.nextInt(queries.length)],
                    500 + RNG.nextInt(3000));
        }, 8, 10 + RNG.nextInt(16), TimeUnit.SECONDS);

        // ── 缓存操作 (每 5-10 秒) ──
        scheduler.scheduleWithFixedDelay(() -> {
            String[] ops = {"GET", "SET", "DEL"};
            String key = String.format("cache:%s:%s",
                    new String[]{"product", "user", "order"}[RNG.nextInt(3)],
                    RNG.nextInt(10000));
            svc.cacheOperation(key, ops[RNG.nextInt(ops.length)], RNG.nextDouble() > 0.3);
        }, 3, 5 + RNG.nextInt(6), TimeUnit.SECONDS);

        // ── 偶发系统告警 (每 30-90 秒) ──
        scheduler.scheduleWithFixedDelay(() -> {
            String[][] alerts = {
                    {"Redis连接池", "活跃连接数:48/50, 接近阈值"},
                    {"数据库连接池", "等待队列长度:15, 超时风险"},
                    {"消息队列", "Kafka topic:order-events 消费延迟:3200ms"},
                    {"CPU使用率", "节点 node-03 CPU:87%, 触发80%阈值"},
                    {"磁盘空间", "/data/logs 使用率:92%, 剩余:8.5GB"},
            };
            String[] alert = alerts[RNG.nextInt(alerts.length)];
            svc.systemAlert(alert[0], alert[1]);
        }, 20, 30 + RNG.nextInt(61), TimeUnit.SECONDS);

        // 优雅关闭
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("===== 业务模拟器关闭, 总计生成日志事件数: ~xxx =====");
            scheduler.shutdown();
        }));

        // 主线程阻塞
        Thread.currentThread().join();
    }
}
