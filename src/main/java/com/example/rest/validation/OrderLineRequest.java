package com.example.rest.validation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Một dòng hàng trong {@link OrderRequest}.
 * Dùng {@code Integer} (không phải {@code int}) để {@code @NotNull} có tác dụng khi client bỏ trống.
 */
public record OrderLineRequest(
        @NotBlank(message = "SKU không được trống") @Sku String sku,

        @NotNull(message = "Số lượng là bắt buộc")
        @Min(value = 1, message = "Số lượng tối thiểu là {value}")
        @Max(value = 100, message = "Số lượng tối đa là {value}")
        Integer quantity) {
}
