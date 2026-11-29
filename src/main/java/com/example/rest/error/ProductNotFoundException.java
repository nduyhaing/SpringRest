package com.example.rest.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Lỗi 404 "không tìm thấy sản phẩm" – kế thừa {@link ErrorResponseException}.
 *
 * <p><b>Cách 1 để tạo ProblemDetail: exception "tự mang" response.</b> {@code ErrorResponseException}
 * (Spring 6+) chứa sẵn status + một {@link ProblemDetail}. Khi exception bay ra khỏi controller,
 * {@code ResponseEntityExceptionHandler} (lớp cha của {@code GlobalExceptionHandler}) tự chuyển nó
 * thành response {@code application/problem+json} – không cần viết {@code @ExceptionHandler} riêng.
 *
 * <p>Ưu điểm: thông tin lỗi (status, type, property tuỳ biến như {@code productId}) nằm ngay cạnh
 * nơi phát sinh lỗi. Nhược: tầng service "biết" về HTTP. Nếu muốn service hoàn toàn độc lập HTTP,
 * hãy ném exception thuần rồi map trong {@code @RestControllerAdvice} (xem {@link OutOfStockException}).
 */
public class ProductNotFoundException extends ErrorResponseException {

    public ProductNotFoundException(long id) {
        super(HttpStatus.NOT_FOUND, problem("Không tìm thấy sản phẩm có id = " + id, "productId", id), null);
    }

    private ProductNotFoundException(String sku) {
        super(HttpStatus.NOT_FOUND, problem("Không tìm thấy sản phẩm có SKU = " + sku, "sku", sku), null);
    }

    public static ProductNotFoundException bySku(String sku) {
        return new ProductNotFoundException(sku);
    }

    private static ProblemDetail problem(String detail, String key, Object value) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, detail);
        pd.setType(ProblemTypes.PRODUCT_NOT_FOUND);
        pd.setTitle("Không tìm thấy sản phẩm");
        pd.setProperty(key, value); // property tuỳ biến ⇒ xuất hiện ở cấp gốc của JSON
        return pd;
    }
}
