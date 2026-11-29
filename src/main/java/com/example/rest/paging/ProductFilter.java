package com.example.rest.paging;

import java.math.BigDecimal;

import com.example.rest.store.Category;
import com.example.rest.store.Product;
import com.example.rest.store.ProductSpecifications;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.springframework.data.jpa.domain.Specification;

/**
 * Bộ lọc từ query param, nhận bằng {@code @ModelAttribute} – mọi field đều tuỳ chọn.
 *
 * <p>{@code GET /api/catalog/products?category=LAPTOP&minPrice=500&maxPrice=2000&q=pro&inStock=true}
 *
 * <p>Có validation (kể cả ràng buộc chéo {@code minPrice <= maxPrice} qua {@code @AssertTrue}) –
 * sai ⇒ 400 ProblemDetail như mọi lỗi validation khác.
 */
public record ProductFilter(
        Category category,
        @PositiveOrZero(message = "minPrice không được âm") BigDecimal minPrice,
        @PositiveOrZero(message = "maxPrice không được âm") BigDecimal maxPrice,
        @Size(max = 50, message = "Từ khoá tối đa {max} ký tự") String q,
        Boolean inStock) {

    @AssertTrue(message = "minPrice phải nhỏ hơn hoặc bằng maxPrice")
    public boolean isPriceRangeValid() {
        return minPrice == null || maxPrice == null || minPrice.compareTo(maxPrice) <= 0;
    }

    /** Chuyển bộ lọc thành Specification – param nào null thì bỏ qua. */
    public Specification<Product> toSpecification() {
        return ProductSpecifications.allOf(
                ProductSpecifications.hasCategory(category),
                ProductSpecifications.priceAtLeast(minPrice),
                ProductSpecifications.priceAtMost(maxPrice),
                ProductSpecifications.nameContains(q),
                ProductSpecifications.inStock(inStock));
    }
}
