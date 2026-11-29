package com.example.rest.crosscutting;

import java.util.Locale;
import java.util.Map;

import com.example.rest.store.Category;

import org.springframework.core.convert.converter.Converter;

/**
 * FEATURE 10: <b>Converter</b> – chuyển String (từ path/query/header) sang kiểu Java.
 *
 * <p>Spring có sẵn String ⇒ enum nhưng phân biệt hoa thường: {@code ?category=laptop} ⇒ 400.
 * Converter này chấp nhận: chữ thường/hoa, tên tiếng Việt không dấu ({@code sach}, {@code dien-thoai})
 * và tiền tố SKU ({@code LAP}). Đăng ký ở {@link WebConfig#addFormatters} ⇒ áp dụng cho MỌI
 * {@code @PathVariable}/{@code @RequestParam}/{@code @ModelAttribute} kiểu {@link Category}.
 *
 * <p>Lưu ý: Converter KHÔNG ảnh hưởng tới JSON body ({@code @RequestBody}) – JSON do Jackson đọc,
 * muốn tuỳ biến thì dùng {@code @JsonCreator}/{@code @JsonAlias} hoặc cấu hình Jackson.
 *
 * <p>Giá trị không hợp lệ: ném {@code IllegalArgumentException} ⇒ Spring bọc thành
 * {@code MethodArgumentTypeMismatchException} ⇒ 400.
 */
public class StringToCategoryConverter implements Converter<String, Category> {

    private static final Map<String, Category> ALIASES = Map.of(
            "may-tinh", Category.LAPTOP,
            "dien-thoai", Category.PHONE,
            "sach", Category.BOOK,
            "phu-kien", Category.ACCESSORY);

    @Override
    public Category convert(String source) {
        String value = source.trim();
        Category alias = ALIASES.get(value.toLowerCase(Locale.ROOT));
        if (alias != null) {
            return alias;
        }
        for (Category c : Category.values()) {
            if (c.name().equalsIgnoreCase(value) || c.skuPrefix().equalsIgnoreCase(value)) {
                return c;
            }
        }
        throw new IllegalArgumentException("Danh mục không hợp lệ: " + source);
    }
}
