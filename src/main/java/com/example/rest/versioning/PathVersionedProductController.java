package com.example.rest.versioning;

import com.example.rest.store.ProductService;
import com.example.rest.versioning.VersionedProductController.ProductV1;
import com.example.rest.versioning.VersionedProductController.ProductV2;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 7 (tiếp): phiên bản nằm trong <b>path</b> – {@code /api/v1/...}, {@code /api/v2/...}.
 *
 * <p>Phiên bản được đọc bởi {@code PathApiVersionResolver} đăng ký trong {@link ApiVersionConfig}
 * (đoạn path thứ 1, tính từ 0: {@code api}=0, {@code v2}=1). Parser mặc định
 * ({@code SemanticApiVersionParser}) bỏ qua tiền tố không phải số nên "v2" ⇒ 2.0.
 *
 * <p>Pattern phải chứa biến cho đoạn version ({@code {ver}}) để mapping khớp được mọi "v1/v2...";
 * regex {@code v\d+} tránh khớp nhầm các URL khác như {@code /api/hateoas/products/1}.
 *
 * <pre>
 * curl localhost:18082/api/v1/products/1   ⇒ ProductV1
 * curl localhost:18082/api/v2/products/1   ⇒ ProductV2
 * curl localhost:18082/api/v3/products/1   ⇒ 400 (3.0 không được hỗ trợ)
 * </pre>
 * Versioning theo path dễ thấy, dễ cache, dễ test bằng trình duyệt; nhược điểm là URL của "cùng
 * một tài nguyên" thay đổi theo phiên bản. Header/media type "đúng REST" hơn nhưng khó thử hơn.
 */
@RestController
public class PathVersionedProductController {

    private final ProductService productService;

    public PathVersionedProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping(path = "/api/{ver:v\\d+}/products/{id}", version = "1.0")
    public ProductV1 v1(@PathVariable long id) {
        return ProductV1.from(productService.get(id));
    }

    @GetMapping(path = "/api/{ver:v\\d+}/products/{id}", version = "2.0+")
    public ProductV2 v2(@PathVariable long id) {
        return ProductV2.from(productService.get(id));
    }
}
