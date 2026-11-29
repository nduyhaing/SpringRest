package com.example.rest.dto;

import com.example.rest.store.Product;

/**
 * Chuyển Entity ⇄ DTO. Viết tay cho rõ ràng; dự án lớn có thể dùng MapStruct (sinh code lúc compile).
 */
public final class ProductMapper {

    private ProductMapper() {
    }

    public static ProductResponse toResponse(Product p) {
        return new ProductResponse(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getCategory(),
                p.getPrice(), p.getStock(), p.getStock() > 0, p.getCreatedAt(), p.getUpdatedAt(), p.getVersion());
    }

    public static Product toEntity(ProductRequest r) {
        return new Product(r.sku(), r.name(), r.description(), r.category(), r.price(), r.stock());
    }
}
