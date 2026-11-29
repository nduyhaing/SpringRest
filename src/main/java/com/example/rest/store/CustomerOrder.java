package com.example.rest.store;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Entity "Đơn hàng". Tên bảng là {@code orders} vì {@code ORDER} là từ khoá SQL.
 *
 * <p>Đơn hàng có cấu trúc <b>lồng nhau</b>: địa chỉ giao hàng ({@link ShippingAddress} –
 * {@code @Embedded}, nằm chung bảng) và danh sách dòng hàng ({@link OrderLine} –
 * {@code @ElementCollection}, bảng phụ {@code order_lines}). Cấu trúc lồng này là lý do
 * request tạo đơn ({@code OrderRequest}) dùng để minh hoạ <b>nested validation</b>.
 */
@Entity
@Table(name = "orders")
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String customerEmail;

    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.NEW;

    @Embedded
    private ShippingAddress shippingAddress;

    @ElementCollection // mặc định LAZY ⇒ phải map sang DTO bên trong transaction (xem OrderService)
    @CollectionTable(name = "order_lines")
    private List<OrderLine> lines = new ArrayList<>();

    private String note;

    private Instant createdAt;

    protected CustomerOrder() {
    }

    public CustomerOrder(String customerEmail, ShippingAddress shippingAddress, String note) {
        this.customerEmail = customerEmail;
        this.shippingAddress = shippingAddress;
        this.note = note;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public void addLine(OrderLine line) {
        lines.add(line);
    }

    /** Tổng tiền = Σ (đơn giá × số lượng). */
    public BigDecimal total() {
        return lines.stream()
                .map(l -> l.getUnitPrice().multiply(BigDecimal.valueOf(l.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Chỉ dùng khi seed dữ liệu mẫu (để có đơn hàng ở nhiều thời điểm khác nhau). */
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public ShippingAddress getShippingAddress() {
        return shippingAddress;
    }

    public List<OrderLine> getLines() {
        return lines;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
