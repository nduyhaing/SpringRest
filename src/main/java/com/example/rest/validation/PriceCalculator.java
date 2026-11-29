package com.example.rest.validation;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

/**
 * FEATURE 3: <b>method validation ở tầng service</b> (không liên quan HTTP).
 *
 * <p>{@code @Validated} trên class ⇒ Spring bọc bean bằng proxy AOP ({@code MethodValidationPostProcessor},
 * Boot tự cấu hình). Mỗi lần gọi method, proxy kiểm tra ràng buộc trên tham số (và giá trị trả về).
 * Vi phạm ⇒ {@link jakarta.validation.ConstraintViolationException} ⇒ advice map thành 400.
 *
 * <p>Ích lợi: bảo vệ "hợp đồng" của service dù được gọi từ REST, message queue hay scheduled job.
 * Lưu ý: gọi nội bộ {@code this.calculate(...)} trong cùng class sẽ KHÔNG đi qua proxy ⇒ không validate.
 */
@Service
@Validated
public class PriceCalculator {

    /** Tổng tiền = đơn giá × số lượng × (1 - giảm giá%). */
    public BigDecimal calculate(@NotNull @DecimalMin("0.01") BigDecimal unitPrice,
                                @Min(1) @Max(1000) int quantity,
                                @Min(0) @Max(50) int discountPercent) {
        BigDecimal gross = unitPrice.multiply(BigDecimal.valueOf(quantity));
        BigDecimal factor = BigDecimal.valueOf(100 - discountPercent).divide(BigDecimal.valueOf(100));
        return gross.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }
}
