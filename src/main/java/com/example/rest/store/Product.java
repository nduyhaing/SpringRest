package com.example.rest.store;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Version;

/**
 * Entity JPA "Sản phẩm" – lưu trong H2 in-memory.
 *
 * <p><b>Vì sao entity KHÔNG được trả thẳng ra API?</b> Entity là mô hình lưu trữ (có
 * {@code version}, quan hệ lazy, field nội bộ...). Nếu serialize thẳng ra JSON thì:
 * (1) API bị "dính" vào cấu trúc bảng – đổi cột là vỡ client; (2) dễ lộ dữ liệu nội bộ;
 * (3) quan hệ lazy gây {@code LazyInitializationException} hoặc vòng lặp vô hạn.
 * Vì vậy mọi controller trả về DTO ({@code ProductResponse}) – xem package {@code dto}.
 *
 * <p><b>{@code @Version}</b> bật <i>optimistic locking</i>: mỗi lần UPDATE, Hibernate tăng
 * {@code version} và thêm {@code WHERE version = ?}. Nếu 2 người cùng sửa, người thứ hai nhận
 * {@code ObjectOptimisticLockingFailureException} (ta map thành 409). Giá trị {@code version}
 * cũng được dùng làm <b>ETag</b> (package {@code caching}) để client làm "If-Match".
 */
@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // H2 tự tăng id (cột IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 8) // SKU là duy nhất, dạng LAP-0001
    private String sku;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING) // lưu tên enum ("LAPTOP") thay vì số thứ tự – an toàn khi thêm enum mới
    @Column(nullable = false, length = 20)
    private Category category;

    @Column(nullable = false, precision = 10, scale = 2) // tiền: luôn dùng BigDecimal, không dùng double
    private BigDecimal price;

    private int stock;

    private Instant createdAt;

    private Instant updatedAt; // dùng làm header Last-Modified

    @Version
    private Long version;

    /** JPA yêu cầu constructor không tham số (có thể protected). */
    protected Product() {
    }

    public Product(String sku, String name, String description, Category category, BigDecimal price, int stock) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.category = category;
        this.price = price;
        this.stock = stock;
    }

    /** Callback JPA: chạy ngay trước INSERT. */
    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
    }

    /** Callback JPA: chạy ngay trước UPDATE. */
    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    // ---------------- getter / setter ----------------

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
