package org.example.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 订单模型 — 电商生产环境中的真实业务对象.
 * 实现 Serializable 是为了：
 *   1. 支持缓存 (如 Redis 序列化)
 *   2. 支持分布式 session 复制
 *   3. 支持消息队列传输 (如 Kafka 中使用 Java 序列化)
 */
public class Order implements Serializable {
    private static final long serialVersionUID = 1L;

    private String orderId;
    private String customerName;     // 用户输入 — 攻击者可控！(Log4Shell 注入点)
    private String phone;
    private String address;          // 用户输入 — 攻击者可控！
    private List<OrderItem> items;
    private String notes;            // 用户备注 — 攻击者可控！
    private BigDecimal totalAmount;

    public Order() {}

    public Order(String orderId, String customerName, String phone,
                 String address, List<OrderItem> items, String notes) {
        this.orderId = orderId;
        this.customerName = customerName;
        this.phone = phone;
        this.address = address;
        this.items = items;
        this.notes = notes;
        this.totalAmount = BigDecimal.ZERO;
        if (items != null) {
            for (OrderItem item : items) {
                totalAmount = totalAmount.add(item.getSubtotal());
            }
        }
    }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public List<OrderItem> getItems() { return items; }
    public void setItems(List<OrderItem> items) { this.items = items; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public BigDecimal getTotalAmount() { return totalAmount; }

    @Override
    public String toString() {
        return "Order{" +
                "orderId='" + orderId + '\'' +
                ", customerName='" + customerName + '\'' +
                ", phone='" + phone + '\'' +
                ", address='" + address + '\'' +
                ", notes='" + notes + '\'' +
                ", totalAmount=" + totalAmount +
                '}';
    }

    public static class OrderItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String productName;  // 商品名 — 用户输入！
        private int quantity;
        private BigDecimal unitPrice;

        public OrderItem() {}

        public OrderItem(String productName, int quantity, BigDecimal unitPrice) {
            this.productName = productName;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }

        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }

        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }

        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

        public BigDecimal getSubtotal() {
            if (unitPrice == null) return BigDecimal.ZERO;
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }
}
