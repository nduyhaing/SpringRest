package com.example.rest.validation;

import java.util.regex.Pattern;

import com.example.rest.store.Category;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Logic kiểm tra cho {@link Sku}.
 *
 * <p>Quy ước quan trọng: trả {@code true} khi giá trị là {@code null}. "Bắt buộc có giá trị" là việc
 * của {@code @NotNull}/{@code @NotBlank}; tách bạch như vậy giúp {@code @Sku} dùng được cả cho field
 * tuỳ chọn.
 *
 * <p>Validator được Spring tạo qua {@code SpringConstraintValidatorFactory} ⇒ có thể inject bean
 * (ví dụ repository để kiểm tra trùng) qua constructor nếu cần.
 */
public class SkuValidator implements ConstraintValidator<Sku, String> {

    private static final Pattern FORMAT = Pattern.compile("^[A-Z]{3}-\\d{4}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }
        if (!FORMAT.matcher(value).matches()) {
            return false; // dùng message mặc định của annotation ({product.sku.invalid})
        }
        String prefix = value.substring(0, 3);
        if (!Category.isKnownPrefix(prefix)) {
            // thay message mặc định bằng message cụ thể hơn
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                            "Tiền tố SKU '" + prefix + "' không thuộc danh mục nào (LAP, PHO, BOK, ACC)")
                    .addConstraintViolation();
            return false;
        }
        return true;
    }
}
