package com.example.rest.client;

import java.math.BigDecimal;

/**
 * Mô hình sản phẩm <b>phía client</b>.
 *
 * <p>Client không dùng lại {@code ProductResponse} của server: hai bên là 2 hệ thống độc lập, client
 * chỉ khai báo những field nó cần. Field thừa trong JSON bị bỏ qua (Boot cấu hình Jackson
 * {@code FAIL_ON_UNKNOWN_PROPERTIES = false}) ⇒ server thêm field mới không làm vỡ client
 * ("tolerant reader").
 */
public record RemoteProduct(Long id, String sku, String name, BigDecimal price, int stock) {
}
