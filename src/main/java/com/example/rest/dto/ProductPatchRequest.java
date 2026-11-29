package com.example.rest.dto;

import java.math.BigDecimal;

import com.example.rest.store.Category;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * DTO cho PATCH – cập nhật <b>một phần</b>.
 *
 * <p>Khác PUT (gửi toàn bộ tài nguyên, field thiếu = xoá), PATCH chỉ gửi field cần đổi. Ở đây ta
 * dùng quy ước đơn giản kiểu <i>JSON Merge Patch</i> (RFC 7396): field nào {@code null}/không gửi
 * thì giữ nguyên. Hạn chế của cách này: không phân biệt được "không gửi" và "muốn set null".
 * Nếu cần phân biệt, dùng {@code Optional}/{@code JsonNullable} hoặc JSON Patch (RFC 6902).
 *
 * <p>Vì mọi field đều tuỳ chọn nên không có {@code @NotNull}; các ràng buộc còn lại chỉ áp dụng
 * khi field có giá trị (Bean Validation coi {@code null} là hợp lệ với {@code @Size}, {@code @DecimalMin}...).
 */
public record ProductPatchRequest(
        @Size(min = 2, max = 100, message = "Tên phải từ {min} đến {max} ký tự") String name,
        @Size(max = 500) String description,
        Category category,
        @DecimalMin(value = "0.01", message = "Giá phải >= {value}") BigDecimal price,
        @PositiveOrZero(message = "Tồn kho không được âm") Integer stock) {
}
