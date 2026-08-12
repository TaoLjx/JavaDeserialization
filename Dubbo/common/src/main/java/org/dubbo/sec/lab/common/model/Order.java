package org.dubbo.sec.lab.common.model;

import java.io.Serializable;
import java.math.BigDecimal;

public class Order implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private Long userId;
    private String product;
    private BigDecimal amount;

    public Order() {}

    public Order(Long id, Long userId, String product, BigDecimal amount) {
        this.id = id;
        this.userId = userId;
        this.product = product;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getProduct() { return product; }
    public void setProduct(String product) { this.product = product; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    @Override
    public String toString() {
        return "Order{id=" + id + ", userId=" + userId + ", product='" + product + "', amount=" + amount + "}";
    }
}
