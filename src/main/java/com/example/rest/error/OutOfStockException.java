package com.example.rest.error;

/**
 * Hết hàng – exception <b>thuần Java</b>, không biết gì về HTTP.
 *
 * <p><b>Cách 2 để tạo ProblemDetail: map trong {@code @RestControllerAdvice}.</b> Service ném
 * exception nghiệp vụ; {@link GlobalExceptionHandler#handleOutOfStock} quyết định nó thành
 * 409 Conflict với các property {@code sku}, {@code requested}, {@code available}.
 * Cách này giữ tầng nghiệp vụ sạch, độc lập với web.
 */
public class OutOfStockException extends RuntimeException {

    private final String sku;
    private final int requested;
    private final int available;

    public OutOfStockException(String sku, int requested, int available) {
        super("Sản phẩm " + sku + " chỉ còn " + available + ", không đủ " + requested);
        this.sku = sku;
        this.requested = requested;
        this.available = available;
    }

    public String getSku() {
        return sku;
    }

    public int getRequested() {
        return requested;
    }

    public int getAvailable() {
        return available;
    }
}
