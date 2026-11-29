package com.example.rest.error;

import java.net.URI;

/**
 * Các URI định danh loại lỗi (trường {@code type} của ProblemDetail – RFC 9457).
 *
 * <p>{@code type} là "mã lỗi" ổn định mà client có thể dựa vào để xử lý (thay vì so sánh chuỗi
 * {@code detail} vốn có thể đổi/dịch). Theo RFC, URI này <i>nên</i> trỏ tới trang tài liệu mô tả
 * lỗi; không có thì dùng mặc định {@code about:blank}.
 */
public final class ProblemTypes {

    private static final String BASE = "https://api.example.com/problems/";

    public static final URI VALIDATION = URI.create(BASE + "validation-error");
    public static final URI PRODUCT_NOT_FOUND = URI.create(BASE + "product-not-found");
    public static final URI DUPLICATE_SKU = URI.create(BASE + "duplicate-sku");
    public static final URI OUT_OF_STOCK = URI.create(BASE + "out-of-stock");
    public static final URI PRECONDITION_FAILED = URI.create(BASE + "precondition-failed");
    public static final URI CONCURRENT_MODIFICATION = URI.create(BASE + "concurrent-modification");
    public static final URI INTERNAL = URI.create(BASE + "internal-error");

    private ProblemTypes() {
    }
}
