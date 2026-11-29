package com.example.rest.validation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.rest.store.CustomerOrder;
import com.example.rest.store.OrderStatus;

/** DTO đầu ra của đơn hàng (map từ entity bên trong transaction để tránh LazyInitializationException). */
public record OrderResponse(Long id, String customerEmail, OrderStatus status, AddressRequest shippingAddress,
                            List<Line> lines, BigDecimal total, String note, Instant createdAt) {

    public record Line(String sku, int quantity, BigDecimal unitPrice) {
    }

    public static OrderResponse from(CustomerOrder o) {
        var a = o.getShippingAddress();
        return new OrderResponse(o.getId(), o.getCustomerEmail(), o.getStatus(),
                a == null ? null : new AddressRequest(a.getStreet(), a.getCity(), a.getZipCode()),
                o.getLines().stream().map(l -> new Line(l.getSku(), l.getQuantity(), l.getUnitPrice())).toList(),
                o.total(), o.getNote(), o.getCreatedAt());
    }
}
