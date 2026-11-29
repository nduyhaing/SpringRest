package com.example.rest.versioning;

import java.math.BigDecimal;

import com.example.rest.store.Category;
import com.example.rest.store.Product;
import com.example.rest.store.ProductService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 7: API versioning gốc của Spring Framework 7 / Boot 4.
 *
 * <h2>Vấn đề</h2>
 * API đã phát hành thì client cũ vẫn đang gọi. Muốn đổi cấu trúc response (ví dụ {@code price} từ
 * số thành object {@code {amount, currency}}) mà không làm vỡ client cũ ⇒ phục vụ song song nhiều phiên bản.
 *
 * <h2>Boot 3 làm thế nào?</h2>
 * Tự lo: {@code /v1/...}, {@code /v2/...} hoặc {@code @GetMapping(headers = "X-API-Version=2")}, tự
 * kiểm tra phiên bản không hỗ trợ.
 *
 * <h2>Boot 4</h2>
 * Thêm {@code version = "..."} vào mapping. <i>Cách đọc</i> phiên bản từ request cấu hình MỘT chỗ
 * ({@code spring.mvc.apiversion.*} trong application.properties + bean trong {@link ApiVersionConfig}):
 * <ul>
 *   <li>Header: {@code X-API-Version: 2.0}</li>
 *   <li>Query param: {@code ?api-version=2.0}</li>
 *   <li>Tham số media type: {@code Accept: application/json;v=2.0}</li>
 *   <li>Đoạn path: {@code /api/v2/...} (xem {@link PathVersionedProductController})</li>
 * </ul>
 * Không gửi phiên bản ⇒ dùng {@code spring.mvc.apiversion.default} (1.0). Gửi phiên bản không nằm
 * trong {@code supported} ⇒ <b>400</b> ({@code InvalidApiVersionException}) tự động.
 *
 * <p>{@code version = "2.0+"} là "baseline": khớp 2.0 và MỌI phiên bản sau (2.1, 3.0...) cho đến khi
 * có mapping cụ thể hơn – không phải sao chép endpoint mỗi lần tăng version.
 *
 * <p>Mapping KHÔNG khai báo {@code version} (mọi controller khác trong project) khớp với mọi phiên bản.
 *
 * <pre>
 * curl localhost:18082/api/versioning/products/1                              ⇒ v1 (mặc định)
 * curl -H "X-API-Version: 2.0" localhost:18082/api/versioning/products/1      ⇒ v2
 * curl "localhost:18082/api/versioning/products/1?api-version=2.0"            ⇒ v2
 * curl -H "Accept: application/json;v=2.0" localhost:18082/api/versioning/products/1 ⇒ v2
 * curl -H "X-API-Version: 9.0" localhost:18082/api/versioning/products/1      ⇒ 400
 * </pre>
 */
@RestController
@RequestMapping("/api/versioning/products")
public class VersionedProductController {

    private final ProductService productService;

    public VersionedProductController(ProductService productService) {
        this.productService = productService;
    }

    /** v1: phẳng, giá là số. Đã đánh dấu deprecated (header Deprecation/Sunset – xem ApiVersionConfig). */
    @GetMapping(path = "/{id}", version = "1.0")
    public ProductV1 v1(@PathVariable long id) {
        return ProductV1.from(productService.get(id));
    }

    /** v2 trở lên: giá thành object có đơn vị tiền tệ, thêm tồn kho. */
    @GetMapping(path = "/{id}", version = "2.0+")
    public ProductV2 v2(@PathVariable long id) {
        return ProductV2.from(productService.get(id));
    }

    /** Biểu diễn phiên bản 1. */
    public record ProductV1(Long id, String name, BigDecimal price) {
        static ProductV1 from(Product p) {
            return new ProductV1(p.getId(), p.getName(), p.getPrice());
        }
    }

    /** Biểu diễn phiên bản 2 – breaking change: {@code price} đổi kiểu. */
    public record ProductV2(Long id, String sku, String name, Category category, Money price, int stock) {
        static ProductV2 from(Product p) {
            return new ProductV2(p.getId(), p.getSku(), p.getName(), p.getCategory(), new Money(p.getPrice(), "USD"), p.getStock());
        }
    }

    public record Money(BigDecimal amount, String currency) {
    }
}
