package org.example;

import org.apache.log4j.Logger;

import java.util.Random;
import java.util.UUID;

/**
 * 订单服务 — 模拟电商核心业务流程，输出符合真实业务规范的日志。
 * 所有日志通过 Log4j 记录，再由 SocketAppender 发送到集中式日志收集服务器。
 */
public class OrderService {

    private static final Logger LOG = Logger.getLogger(OrderService.class);
    private static final Random RNG = new Random();

    private static final String[] PRODUCTS = {
            "iPhone 15 Pro", "MacBook Air M4", "AirPods Pro 2", "iPad Mini 7",
            "Apple Watch Ultra 2", "Sony WH-1000XM5", "Samsung Galaxy S24", "Dell XPS 15"
    };
    private static final String[] USERS = {
            "zhangsan", "lisi", "wangwu", "zhaoliu", "sunqi", "qianba",
            "zhoujiu", "wushixiong", "zhengyi", "chener"
    };
    private static final String[] PAY_METHODS = {"微信支付", "支付宝", "中国银联", "招商银行信用卡"};
    private static final String[] CARRIERS = {"顺丰速运", "中通快递", "圆通速递", "京东物流", "韵达快递"};
    private static final String[] IP_POOL = {
            "192.168.10.15", "192.168.10.22", "192.168.10.38", "192.168.20.5",
            "10.0.1.100", "10.0.1.200", "172.16.0.50", "172.16.0.88"
    };

    // ========================== 用户模块 ==========================

    /** 用户登录 */
    public boolean userLogin(String username, String ip) {
        boolean success = RNG.nextDouble() > 0.04;
        if (success) {
            LOG.info(String.format("[用户登录] 用户:%-12s IP:%-16s 状态:成功", username, ip));
        } else {
            LOG.warn(String.format("[用户登录] 用户:%-12s IP:%-16s 状态:失败 原因:密码错误", username, ip));
        }
        return success;
    }

    /** 用户注册 */
    public void userRegister(String username, String phone) {
        LOG.info(String.format("[用户注册] 用户:%-12s 手机:%-11s 来源:%-4s 状态:成功",
                username, phone, RNG.nextBoolean() ? "APP" : "H5"));
    }

    // ========================== 商品模块 ==========================

    /** 商品搜索 */
    public void productSearch(String keyword, int resultCount) {
        long elapsed = 20 + RNG.nextInt(200);
        if (elapsed > 150) {
            LOG.warn(String.format("[商品搜索] 关键词:%-16s 结果数:%-4d 耗时:%dms (慢查询)",
                    keyword, resultCount, elapsed));
        } else {
            LOG.info(String.format("[商品搜索] 关键词:%-16s 结果数:%-4d 耗时:%dms",
                    keyword, resultCount, elapsed));
        }
    }

    /** 商品详情浏览 */
    public void productView(String productId, String userId) {
        LOG.info(String.format("[商品浏览] 用户:%-12s 商品:%-20s", userId, productId));
    }

    // ========================== 订单模块 ==========================

    /** 创建订单 */
    public String createOrder(String userId) {
        String product = PRODUCTS[RNG.nextInt(PRODUCTS.length)];
        int quantity = RNG.nextInt(5) + 1;
        double price = 99.0 + RNG.nextDouble() * 9999;
        double amount = Math.round(price * quantity * 100.0) / 100.0;
        String orderId = "ORD" + System.currentTimeMillis() % 100000000 + String.format("%04d", RNG.nextInt(10000));

        LOG.info(String.format("[创建订单] 用户:%-12s 订单:%-16s 商品:%-20s 数量:%-2d 单价:¥%-10.2f 总金额:¥%-10.2f",
                userId, orderId, product, quantity, price, amount));

        if (RNG.nextDouble() < 0.05) {
            LOG.error(String.format("[创建订单失败] 订单:%-16s 商品:%-20s 原因:库存不足 可用库存:%-3d",
                    orderId, product, RNG.nextInt(10)));
            return null;
        }
        return orderId;
    }

    /** 处理支付 */
    public boolean processPayment(String orderId, double amount, String method) {
        LOG.info(String.format("[支付处理] 订单:%-16s 金额:¥%-10.2f 方式:%-16s 流水号:%-36s",
                orderId, amount, method, UUID.randomUUID().toString()));

        try {
            Thread.sleep(RNG.nextInt(150));
        } catch (InterruptedException ignored) {
        }

        if (RNG.nextDouble() < 0.03) {
            LOG.warn(String.format("[支付失败] 订单:%-16s 金额:¥%-10.2f 原因:%-12s",
                    orderId, amount, RNG.nextBoolean() ? "余额不足" : "银行卡已过期"));
            return false;
        }
        LOG.info(String.format("[支付成功] 订单:%-16s 金额:¥%-10.2f 交易号:%-36s",
                orderId, amount, UUID.randomUUID().toString()));
        return true;
    }

    /** 订单发货 */
    public void shipOrder(String orderId) {
        String carrier = CARRIERS[RNG.nextInt(CARRIERS.length)];
        String trackingNo = "SF" + System.currentTimeMillis();
        LOG.info(String.format("[订单发货] 订单:%-16s 物流:%-8s 运单号:%-20s 仓库:%-6s",
                orderId, carrier, trackingNo, RNG.nextBoolean() ? "北京仓" : "上海仓"));
    }

    /** 订单退款 */
    public void refundOrder(String orderId, double amount, String reason) {
        LOG.warn(String.format("[订单退款] 订单:%-16s 金额:¥%-10.2f 原因:%-10s 审核状态:待审核",
                orderId, amount, reason));
    }

    // ========================== 运营模块 ==========================

    /** 运营仪表盘查询 */
    public void dashboardQuery() {
        long totalOrders = 10000 + RNG.nextInt(50000);
        long todayOrders = RNG.nextInt(2000);
        double revenue = todayOrders * (200 + RNG.nextDouble() * 3000);
        int activeUsers = 500 + RNG.nextInt(2000);
        double conversion = 3.0 + RNG.nextDouble() * 12;

        LOG.info(String.format("[运营统计] 日订单:%-5d 日营收:¥%-12.2f 日活:%-5d 转化率:%.2f%%",
                todayOrders, revenue, activeUsers, conversion));

        if (todayOrders < 100) {
            LOG.warn(String.format("[运营预警] 日订单异常偏低:%-5d (阈值:100)", todayOrders));
        }
    }

    // ========================== 系统模块 ==========================

    /** 慢查询检测 */
    public void slowQueryDetected(String sql, long elapsedMs) {
        LOG.warn(String.format("[慢SQL告警] 耗时:%-5dms 线程:%-20s 数据源:%s SQL:%.80s",
                elapsedMs, Thread.currentThread().getName(),
                RNG.nextBoolean() ? "master" : "replica", sql));
    }

    /** 缓存操作 */
    public void cacheOperation(String key, String op, boolean hit) {
        if (hit) {
            LOG.debug(String.format("[缓存命中] 操作:%-4s Key:%-30s", op, key));
        } else {
            LOG.info(String.format("[缓存未命中] 操作:%-4s Key:%-30s 将回源查询DB", op, key));
        }
    }

    /** 异常告警 */
    public void systemAlert(String component, String detail) {
        LOG.error(String.format("[系统告警] 组件:%-20s 详情:%s", component, detail));
    }

    // ========================== 辅助方法 ==========================

    public String randomUser() {
        return USERS[RNG.nextInt(USERS.length)];
    }

    public String randomPayMethod() {
        return PAY_METHODS[RNG.nextInt(PAY_METHODS.length)];
    }

    public String randomIp() {
        return IP_POOL[RNG.nextInt(IP_POOL.length)];
    }

    public String randomProduct() {
        return PRODUCTS[RNG.nextInt(PRODUCTS.length)];
    }

    public String randomPhone() {
        return String.format("1%02d%04d%04d", 30 + RNG.nextInt(70), RNG.nextInt(10000), RNG.nextInt(10000));
    }
}
