package com.example.rest.store;

import java.math.BigDecimal;

import jakarta.persistence.Embeddable;

/**
 * Một dòng hàng trong đơn: SKU, số lượng và đơn giá <b>tại thời điểm đặt</b>
 * (lưu lại đơn giá để sau này đổi giá sản phẩm không làm thay đổi đơn cũ).
 */
@Embeddable
public class OrderLine {

    private String sku;
    private int quantity;
    private BigDecimal unitPrice;

    protected OrderLine() {
    }

    public OrderLine(String sku, int quantity, BigDecimal unitPrice) {
        this.sku = sku;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public String getSku() {
        return sku;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }
}
