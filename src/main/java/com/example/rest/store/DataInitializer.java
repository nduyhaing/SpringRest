package com.example.rest.store;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nạp dữ liệu mẫu khi ứng dụng khởi động (H2 in-memory nên mỗi lần chạy lại từ đầu).
 *
 * <p>{@link ApplicationRunner} chạy SAU khi context sẵn sàng, TRƯỚC khi ứng dụng nhận request đầu tiên
 * (với Tomcat, server đã mở cổng nhưng runner chạy rất sớm – đủ cho demo).
 * Cách khác: file {@code data.sql} (Boot chạy tự động) hoặc Flyway/Liquibase cho dự án thật.
 *
 * <p>Sản phẩm id 1 = {@code LAP-0001}, ... SKU theo tiền tố danh mục. Một vài sản phẩm có
 * {@code stock = 0} để thử lọc {@code inStock=false} và link HATEOAS có điều kiện.
 */
@Component
class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final ProductRepository products;
    private final OrderRepository orders;

    DataInitializer(ProductRepository products, OrderRepository orders) {
        this.products = products;
        this.orders = orders;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (products.count() > 0) {
            return;
        }
        List<Product> seed = List.of(
                p("LAP-0001", "MacBook Pro 14", "Apple M4 Pro, 24GB RAM", Category.LAPTOP, "1999.00", 12),
                p("LAP-0002", "Dell XPS 13", "Intel Core Ultra 7, 16GB RAM", Category.LAPTOP, "1299.00", 7),
                p("LAP-0003", "ThinkPad X1 Carbon", "Bàn phím tốt nhất", Category.LAPTOP, "1649.00", 0),
                p("LAP-0004", "ASUS Zenbook 14", "OLED 3K", Category.LAPTOP, "999.00", 20),
                p("LAP-0005", "HP Spectre x360", "Màn hình xoay gập", Category.LAPTOP, "1399.00", 4),
                p("LAP-0006", "Acer Swift Go", "Mỏng nhẹ, giá tốt", Category.LAPTOP, "749.00", 15),
                p("LAP-0007", "MSI Prestige 16", "Card đồ hoạ RTX", Category.LAPTOP, "1499.00", 2),
                p("LAP-0008", "Surface Laptop 7", "Snapdragon X Elite", Category.LAPTOP, "1199.00", 9),
                p("PHO-0001", "iPhone 17 Pro", "Titan, 256GB", Category.PHONE, "1199.00", 30),
                p("PHO-0002", "Galaxy S26", "Camera 200MP", Category.PHONE, "999.00", 25),
                p("PHO-0003", "Pixel 10", "Tensor G5", Category.PHONE, "899.00", 0),
                p("PHO-0004", "Xiaomi 16", "Sạc 120W", Category.PHONE, "699.00", 40),
                p("PHO-0005", "OnePlus 14", "Màn hình 120Hz", Category.PHONE, "799.00", 18),
                p("PHO-0006", "Nothing Phone 4", "Đèn Glyph", Category.PHONE, "599.00", 11),
                p("PHO-0007", "Sony Xperia 1 VII", "Màn hình 4K", Category.PHONE, "1299.00", 3),
                p("BOK-0001", "Spring in Action", "Craig Walls – 6th edition", Category.BOOK, "49.99", 100),
                p("BOK-0002", "Effective Java", "Joshua Bloch – 3rd edition", Category.BOOK, "45.00", 60),
                p("BOK-0003", "Clean Code", "Robert C. Martin", Category.BOOK, "39.90", 0),
                p("BOK-0004", "Designing Data-Intensive Applications", "Martin Kleppmann", Category.BOOK, "55.00", 35),
                p("BOK-0005", "RESTful Web APIs", "Leonard Richardson", Category.BOOK, "42.50", 14),
                p("BOK-0006", "Java Concurrency in Practice", "Brian Goetz", Category.BOOK, "47.00", 22),
                p("BOK-0007", "Domain-Driven Design", "Eric Evans", Category.BOOK, "58.00", 9),
                p("BOK-0008", "Refactoring", "Martin Fowler", Category.BOOK, "44.00", 27),
                p("ACC-0001", "Chuột Logitech MX Master 3S", "Không dây, im lặng", Category.ACCESSORY, "99.00", 50),
                p("ACC-0002", "Bàn phím Keychron K3", "Low-profile, cơ", Category.ACCESSORY, "89.00", 23),
                p("ACC-0003", "Tai nghe Sony WH-1000XM6", "Chống ồn", Category.ACCESSORY, "399.00", 8),
                p("ACC-0004", "Sạc Anker 100W", "GaN, 3 cổng", Category.ACCESSORY, "59.00", 70),
                p("ACC-0005", "Hub USB-C 7-in-1", "HDMI 4K", Category.ACCESSORY, "45.00", 0),
                p("ACC-0006", "Giá đỡ laptop", "Nhôm, gấp gọn", Category.ACCESSORY, "29.00", 33),
                p("ACC-0007", "Ổ SSD di động 1TB", "USB 3.2, 1050MB/s", Category.ACCESSORY, "119.00", 16));
        products.saveAll(seed);

        CustomerOrder o1 = new CustomerOrder("an@example.com", new ShippingAddress("1 Lê Lợi", "Hồ Chí Minh", "700000"), "Giao giờ hành chính");
        o1.addLine(new OrderLine("LAP-0001", 1, new BigDecimal("1999.00")));
        o1.addLine(new OrderLine("ACC-0001", 2, new BigDecimal("99.00")));
        o1.setCreatedAt(Instant.parse("2026-03-15T03:00:00Z"));

        CustomerOrder o2 = new CustomerOrder("binh@example.com", new ShippingAddress("12 Tràng Tiền", "Hà Nội", "100000"), null);
        o2.addLine(new OrderLine("BOK-0001", 3, new BigDecimal("49.99")));
        o2.setCreatedAt(Instant.parse("2026-10-01T08:30:00Z"));
        orders.saveAll(List.of(o1, o2));

        log.info("Đã nạp {} sản phẩm và {} đơn hàng mẫu", products.count(), orders.count());
    }

    private static Product p(String sku, String name, String desc, Category c, String price, int stock) {
        return new Product(sku, name, desc, c, new BigDecimal(price), stock);
    }
}
