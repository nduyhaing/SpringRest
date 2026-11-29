package com.example.rest.crosscutting;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import com.example.rest.dto.ProductMapper;
import com.example.rest.dto.ProductResponse;
import com.example.rest.store.Category;
import com.example.rest.store.OrderService;
import com.example.rest.store.ProductService;
import com.example.rest.validation.OrderResponse;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 10 (demo): dùng các thành phần cross-cutting trong controller.
 */
@RestController
@RequestMapping("/api/crosscutting")
public class CrossCuttingDemoController {

    private final ProductService productService;
    private final OrderService orderService;

    public CrossCuttingDemoController(ProductService productService, OrderService orderService) {
        this.productService = productService;
        this.orderService = orderService;
    }

    /**
     * {@code @CurrentUser} ⇒ {@link CurrentUserArgumentResolver}.
     * <pre>
     * curl -H "X-User-Id: an.nguyen" -H "X-User-Roles: ADMIN,SALES" localhost:18082/api/crosscutting/me
     * curl -i localhost:18082/api/crosscutting/me      ⇒ 401
     * curl localhost:18082/api/crosscutting/whoami     ⇒ anonymous (required = false)
     * </pre>
     */
    @GetMapping("/me")
    public Map<String, Object> me(@CurrentUser UserInfo user) {
        return Map.of("user", user, "isAdmin", user.hasRole("ADMIN"));
    }

    @GetMapping("/whoami")
    public UserInfo whoami(@CurrentUser(required = false) UserInfo user) {
        return user;
    }

    /**
     * {@code @RequestAttribute}: đọc attribute mà Filter đã đặt vào request.
     * {@code curl -H "X-Request-Id: abc-123" -i localhost:18082/api/crosscutting/request-id}
     */
    @GetMapping("/request-id")
    public Map<String, String> requestId(@RequestAttribute(RequestIdFilter.ATTRIBUTE) String requestId) {
        return Map.of("requestId", requestId);
    }

    /**
     * Converter String ⇒ Category không phân biệt hoa thường + alias:
     * {@code curl localhost:18082/api/crosscutting/categories/sach/products}
     * {@code curl localhost:18082/api/crosscutting/categories/laptop/products}
     */
    @GetMapping("/categories/{category}/products")
    public List<ProductResponse> byCategory(@PathVariable Category category) {
        return productService.findAll(category).stream().map(ProductMapper::toResponse).toList();
    }

    /**
     * Formatter cho {@link DateRange}:
     * {@code curl "localhost:18082/api/crosscutting/orders?period=2026-01-01..2026-06-30"}
     */
    @GetMapping("/orders")
    public List<OrderResponse> ordersInPeriod(@RequestParam DateRange period) {
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
        return orderService.createdBetween(period.from().atStartOfDay(zone).toInstant(),
                period.to().plusDays(1).atStartOfDay(zone).toInstant());
    }

    /**
     * Xuất CSV dạng file tải về: {@code produces = text/csv} ép dùng {@link CsvHttpMessageConverter}
     * bất kể Accept; header {@code Content-Disposition: attachment} bảo trình duyệt lưu thành file.
     * {@code curl -i localhost:18082/api/crosscutting/products/export}
     */
    @GetMapping(path = "/products/export", produces = "text/csv")
    public ResponseEntity<List<ProductResponse>> exportCsv() {
        List<ProductResponse> products = productService.findAll(null).stream().map(ProductMapper::toResponse).toList();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("products.csv").build().toString())
                .body(products);
    }
}
