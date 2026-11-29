package com.example.rest.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * <b>Cách 3 (cũ nhất): {@code @ResponseStatus} trên class exception.</b>
 *
 * <p>Spring đọc annotation và trả status tương ứng (ở đây 410 Gone). Đơn giản nhưng không thêm được
 * property tuỳ biến. Lưu ý: vì {@code GlobalExceptionHandler} có handler bắt-tất-cả
 * {@code @ExceptionHandler(Exception.class)}, handler đó phải tự đọc {@code @ResponseStatus}
 * (nếu không, exception này sẽ thành 500) – xem {@code GlobalExceptionHandler#handleUnexpected}.
 */
@ResponseStatus(value = HttpStatus.GONE, reason = "Tính năng này đã ngừng hỗ trợ")
public class LegacyFeatureGoneException extends RuntimeException {

    public LegacyFeatureGoneException() {
        super("legacy feature removed");
    }
}
