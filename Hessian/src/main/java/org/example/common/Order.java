package org.example.common;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * 订单实体 —— 电商核心领域对象，承载完整的订单生命周期数据
 *
 * 设计意图：
 *   使用 Hessian 序列化在微服务间传递，是典型的生产环境做法。
 *   Hessian 相比原生 Java 序列化更高效（二进制、跨语言、更小体积），
 *   在 Dubbo / Spring 等框架中被广泛使用。
 */
public class Order implements Serializable {
    private static final long serialVersionUID = 1L;

    private String orderId;            // 订单号
    private String userId;             // 用户ID
    private String userName;           // 用户名
    private List<OrderItem> items;     // 订单商品明细
    private BigDecimal totalAmount;    // 订单总金额
    private BigDecimal discountAmount; // 优惠金额
    private String shippingAddress;    // 收货地址
    private String contactPhone;       // 联系电话
    private OrderStatus status;        // 订单状态
    private Date createTime;           // 创建时间
    private Date updateTime;           // 更新时间
    private String remark;             // 备注
    private String paymentMethod;      // 支付方式
    private String trackingNumber;     // 物流单号

    // ===== 内嵌商品项 =====
    public static class OrderItem implements Serializable {
        private static final long serialVersionUID = 1L;

        private String productId;
        private String productName;
        private int quantity;
        private BigDecimal unitPrice;
        private BigDecimal subtotal;

        public OrderItem() {}

        public OrderItem(String productId, String productName, int quantity, BigDecimal unitPrice) {
            this.productId = productId;
            this.productName = productName;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
            this.subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
        }

        public String getProductId() { return productId; }
        public void setProductId(String productId) { this.productId = productId; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
        public BigDecimal getSubtotal() { return subtotal; }
        public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }

        @Override
        public String toString() {
            return "OrderItem{productId='" + productId + "', productName='" + productName +
                   "', quantity=" + quantity + ", unitPrice=" + unitPrice + "}";
        }
    }

    // ===== 构造器 =====
    public Order() {}

    public Order(String orderId, String userId, String userName, List<OrderItem> items,
                 BigDecimal totalAmount, String shippingAddress, String contactPhone) {
        this.orderId = orderId;
        this.userId = userId;
        this.userName = userName;
        this.items = items;
        this.totalAmount = totalAmount;
        this.discountAmount = BigDecimal.ZERO;
        this.shippingAddress = shippingAddress;
        this.contactPhone = contactPhone;
        this.status = OrderStatus.PENDING_PAYMENT;
        this.createTime = new Date();
        this.updateTime = new Date();
    }

    // ===== Getters & Setters =====
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public List<OrderItem> getItems() { return items; }
    public void setItems(List<OrderItem> items) { this.items = items; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
    public Date getUpdateTime() { return updateTime; }
    public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    @Override
    public String toString() {
        return "Order{orderId='" + orderId + "', userId='" + userId +
               "', userName='" + userName + "', totalAmount=" + totalAmount +
               ", status=" + status + ", createTime=" + createTime + "}";
    }
}
