package org.example.common;

import java.io.Serializable;

/**
 * 订单状态枚举 —— 生产环境中订单流转的核心状态机
 */
public enum OrderStatus implements Serializable {
    PENDING_PAYMENT("待支付"),
    PAID("已支付"),
    PROCESSING("处理中"),
    SHIPPED("已发货"),
    DELIVERED("已签收"),
    CANCELLED("已取消"),
    REFUNDING("退款中"),
    REFUNDED("已退款");

    private final String description;

    OrderStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
