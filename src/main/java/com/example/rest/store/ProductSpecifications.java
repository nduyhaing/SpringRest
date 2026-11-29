package com.example.rest.store;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.springframework.data.jpa.domain.Specification;

/**
 * Các mảnh điều kiện WHERE tái sử dụng được (JPA Criteria API bọc trong {@link Specification}).
 *
 * <p>Ý tưởng lọc động: mỗi query param tương ứng một Specification. Param nào client không gửi
 * (null) thì trả về {@code null}; method {@link #allOf} loại các phần tử null rồi ghép phần còn lại
 * bằng AND. Nhờ vậy không phải viết hàng chục method
 * {@code findByCategoryAndPriceBetweenAndNameContaining...}.
 *
 * <p>Lưu ý Spring Data JPA 4.x: API null-safety chặt hơn (JSpecify) – đừng truyền {@code null} vào
 * {@code Specification.allOf/where}; dùng {@code Specification.unrestricted()} khi không có điều kiện.
 */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    /** Ghép AND các điều kiện khác null; không có điều kiện nào ⇒ "lấy tất cả". */
    @SafeVarargs
    public static Specification<Product> allOf(Specification<Product>... specs) {
        List<Specification<Product>> present = Arrays.stream(specs).filter(Objects::nonNull).toList();
        return present.isEmpty() ? Specification.unrestricted() : Specification.allOf(present);
    }

    public static Specification<Product> hasCategory(Category category) {
        return category == null ? null : (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    public static Specification<Product> priceAtLeast(BigDecimal min) {
        return min == null ? null : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("price"), min);
    }

    public static Specification<Product> priceAtMost(BigDecimal max) {
        return max == null ? null : (root, query, cb) -> cb.lessThanOrEqualTo(root.get("price"), max);
    }

    /** Tìm gần đúng, không phân biệt hoa thường, trên tên sản phẩm. */
    public static Specification<Product> nameContains(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String pattern = "%" + q.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern);
    }

    /** inStock=true ⇒ stock > 0; inStock=false ⇒ stock = 0; null ⇒ không lọc. */
    public static Specification<Product> inStock(Boolean inStock) {
        if (inStock == null) {
            return null;
        }
        return inStock
                ? (root, query, cb) -> cb.greaterThan(root.get("stock"), 0)
                : (root, query, cb) -> cb.equal(root.get("stock"), 0);
    }
}
