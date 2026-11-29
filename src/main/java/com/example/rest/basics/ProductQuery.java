package com.example.rest.basics;

import java.math.BigDecimal;
import java.util.List;

import com.example.rest.store.Category;

/**
 * "Query object" – gom nhiều query param vào một record, nhận bằng {@code @ModelAttribute}.
 *
 * <p>{@code GET /api/basics/search?q=mac&category=LAPTOP&minPrice=100&tags=new&tags=sale}
 * ⇒ Spring tạo {@code new ProductQuery("mac", LAPTOP, 100, null, [new, sale])} bằng cách khớp TÊN
 * query param với tên tham số constructor của record (constructor binding, Spring 6+).
 *
 * <p>Khi nào dùng? Khi endpoint có nhiều hơn ~3 param lọc: chữ ký method gọn, dễ thêm
 * {@code @Valid}, dễ truyền xuống service.
 */
public record ProductQuery(String q, Category category, BigDecimal minPrice, BigDecimal maxPrice, List<String> tags) {
}
