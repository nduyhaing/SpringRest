package com.example.rest.store;

/**
 * Danh mục sản phẩm.
 *
 * <p>Mỗi danh mục có một <b>tiền tố SKU</b> (3 chữ cái). SKU hợp lệ có dạng {@code LAP-0001}:
 * tiền tố phải khớp một danh mục. Ràng buộc này được kiểm tra bởi annotation tự viết
 * {@link com.example.rest.validation.Sku} (xem package {@code validation}).
 *
 * <p>Khi enum xuất hiện trong URL / query param ({@code ?category=laptop}), Spring dùng
 * {@code Converter<String, Category>} để chuyển đổi. Mặc định Spring phân biệt hoa/thường
 * ({@code LAPTOP} được, {@code laptop} lỗi 400). Package {@code crosscutting} đăng ký
 * {@link com.example.rest.crosscutting.StringToCategoryConverter} để chấp nhận cả chữ thường.
 */
public enum Category {
    LAPTOP("LAP"),
    PHONE("PHO"),
    BOOK("BOK"),
    ACCESSORY("ACC");

    private final String skuPrefix;

    Category(String skuPrefix) {
        this.skuPrefix = skuPrefix;
    }

    public String skuPrefix() {
        return skuPrefix;
    }

    /** Có danh mục nào dùng tiền tố này không? Dùng trong {@code SkuValidator}. */
    public static boolean isKnownPrefix(String prefix) {
        for (Category c : values()) {
            if (c.skuPrefix.equals(prefix)) {
                return true;
            }
        }
        return false;
    }
}
