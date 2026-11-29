package com.example.rest.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * FEATURE 3: <b>annotation ràng buộc tự viết</b> (custom constraint).
 *
 * <p>SKU hợp lệ: {@code XXX-9999} – 3 chữ in hoa, gạch ngang, 4 chữ số – VÀ tiền tố phải là tiền tố
 * của một {@link com.example.rest.store.Category} ({@code LAP, PHO, BOK, ACC}).
 * Regex {@code @Pattern} làm được phần đầu nhưng không kiểm tra được phần "tiền tố hợp lệ" ⇒ cần
 * validator riêng.
 *
 * <p>Một constraint annotation cần đủ 3 thuộc tính bắt buộc theo đặc tả Bean Validation:
 * {@code message}, {@code groups}, {@code payload}; và {@code @Constraint(validatedBy = ...)}
 * trỏ tới class thực thi logic ({@link SkuValidator}).
 *
 * <p>{@code message} dạng {@code {product.sku.invalid}} ⇒ tra trong file
 * {@code src/main/resources/ValidationMessages.properties} (hỗ trợ đa ngôn ngữ).
 *
 * <p>{@code @Target} gồm {@code TYPE_USE} để dùng được trong generic: {@code List<@Sku String>}.
 */
@Documented
@Constraint(validatedBy = SkuValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Sku {

    String message() default "{product.sku.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
