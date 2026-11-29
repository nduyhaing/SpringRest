package com.example.rest.dto;

import java.math.BigDecimal;

import com.example.rest.store.Category;
import com.example.rest.validation.OnCreate;
import com.example.rest.validation.OnUpdate;
import com.example.rest.validation.Sku;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * DTO đầu vào cho tạo mới (POST) và thay thế toàn bộ (PUT) sản phẩm.
 *
 * <p><b>Vì sao dùng Java record cho DTO?</b> Record là bất biến (immutable), tự có constructor,
 * {@code equals/hashCode/toString}, ngắn gọn. Jackson 3 và Spring MVC (data binding) đều hỗ trợ
 * record sẵn: JSON được map vào constructor theo tên component.
 *
 * <p><b>Validation groups</b> – cùng một DTO nhưng luật khác nhau tuỳ thao tác:
 * <ul>
 *   <li>{@code sku}: BẮT BUỘC khi tạo ({@link OnCreate}), nhưng KHÔNG được gửi khi cập nhật
 *       ({@link OnUpdate}) vì SKU là định danh nghiệp vụ không đổi được.</li>
 *   <li>Các ràng buộc không ghi {@code groups} thuộc nhóm {@code Default}. Vì {@code OnCreate} và
 *       {@code OnUpdate} đều {@code extends Default}, chúng cũng được kiểm tra trong cả 2 trường hợp.</li>
 * </ul>
 * Controller chọn nhóm bằng {@code @Validated(OnCreate.class)} – xem {@code ProductController}.
 *
 * <p><b>Mẹo:</b> trong DTO đầu vào nên dùng kiểu bọc ({@code Integer}, {@code BigDecimal}) thay vì
 * kiểu nguyên thuỷ ({@code int}): client bỏ trống field ⇒ giá trị {@code null} ⇒ {@code @NotNull}
 * báo lỗi rõ ràng. Với {@code int}, Jackson 3 mặc định bật {@code FAIL_ON_NULL_FOR_PRIMITIVES}
 * nên request {@code "stock": null} sẽ thành lỗi parse JSON khó hiểu hơn.
 */
public record ProductRequest(

        @NotBlank(groups = OnCreate.class, message = "SKU là bắt buộc khi tạo sản phẩm")
        @Sku(groups = OnCreate.class)
        @Null(groups = OnUpdate.class, message = "Không được đổi SKU khi cập nhật")
        String sku,

        @NotBlank(message = "Tên sản phẩm không được để trống")
        @Size(min = 2, max = 100, message = "Tên phải từ {min} đến {max} ký tự")
        String name,

        @Size(max = 500, message = "Mô tả tối đa {max} ký tự")
        String description,

        @NotNull(message = "Danh mục là bắt buộc")
        Category category,

        @NotNull(message = "Giá là bắt buộc")
        @DecimalMin(value = "0.01", message = "Giá phải >= {value}")
        @Digits(integer = 8, fraction = 2, message = "Giá tối đa {integer} chữ số phần nguyên và {fraction} chữ số thập phân")
        BigDecimal price,

        @NotNull(message = "Tồn kho là bắt buộc")
        @PositiveOrZero(message = "Tồn kho không được âm")
        Integer stock) {
}
