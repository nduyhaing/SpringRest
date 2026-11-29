package com.example.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.example.rest.store.ProductService;
import com.fasterxml.jackson.annotation.JsonView;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 2: DTO với Java record, tuỳ biến Jackson 3, {@code @JsonView}, content negotiation
 * JSON ⇄ XML, {@code produces}/{@code consumes}.
 *
 * <h2>Content negotiation – server chọn định dạng trả về thế nào?</h2>
 * <ol>
 *   <li>Spring xác định các media type client <i>chấp nhận</i>: từ header {@code Accept}, hoặc từ
 *       query param {@code ?format=xml} (đã bật {@code spring.mvc.contentnegotiation.favor-parameter=true}).</li>
 *   <li>Spring liệt kê các media type server <i>có thể tạo</i>: thuộc tính {@code produces} của mapping,
 *       hoặc (nếu không khai báo) tất cả media type của các {@code HttpMessageConverter} ghi được kiểu trả về.</li>
 *   <li>Giao 2 tập trên, chọn cái cụ thể nhất ⇒ chọn converter tương ứng (Jackson JSON / Jackson XML / CSV...).
 *       Không giao được ⇒ <b>406 Not Acceptable</b>.</li>
 * </ol>
 * Có {@code jackson-dataformat-xml} (Jackson 3: groupId {@code tools.jackson.dataformat}) trên
 * classpath ⇒ Boot tự đăng ký {@code JacksonXmlHttpMessageConverter}.
 *
 * <h2>consumes – server nhận định dạng gì?</h2>
 * Dựa trên header {@code Content-Type} của request. Không khớp {@code consumes} ⇒
 * <b>415 Unsupported Media Type</b>.
 */
@RestController
@RequestMapping("/api/dto")
public class DtoDemoController {

    private final ProductService productService;

    public DtoDemoController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Trả JSON hoặc XML tuỳ client:
     * {@code curl -H "Accept: application/xml" .../api/dto/products/1} hoặc {@code ...?format=xml}.
     * {@code produces} giới hạn chỉ 2 định dạng này – xin {@code text/csv} sẽ nhận 406.
     */
    @GetMapping(path = "/products/{id}", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public ProductResponse product(@PathVariable long id) {
        return ProductMapper.toResponse(productService.get(id));
    }

    /** {@code @JsonView(Summary)}: chỉ các field gắn view Summary (không có description, stock, ngày...). */
    @JsonView(Views.Summary.class)
    @GetMapping("/products/{id}/summary")
    public ProductResponse summary(@PathVariable long id) {
        return ProductMapper.toResponse(productService.get(id));
    }

    /** Danh sách (5 sản phẩm đầu) với view Summary – {@code @JsonView} áp dụng cho từng phần tử của List. */
    @JsonView(Views.Summary.class)
    @GetMapping("/products")
    public List<ProductResponse> summaries() {
        return productService.findAll(null).stream().limit(5).map(ProductMapper::toResponse).toList();
    }

    /** {@code @JsonView(Detail)}: Detail extends Summary ⇒ đủ mọi field. */
    @JsonView(Views.Detail.class)
    @GetMapping("/products/{id}/detail")
    public ProductResponse detail(@PathVariable long id) {
        return ProductMapper.toResponse(productService.get(id));
    }

    /**
     * Nhận JSON <b>hoặc</b> XML ({@code consumes}), trả JSON hoặc XML ({@code produces}) – "echo" lại
     * request để thấy Jackson đã đọc được gì. Không chạy validation ở đây (xem package validation).
     *
     * <pre>
     * curl -X POST .../api/dto/echo -H "Content-Type: application/xml" -H "Accept: application/json" \
     *      -d "&lt;ProductRequest&gt;&lt;sku&gt;LAP-0100&lt;/sku&gt;&lt;name&gt;XPS&lt;/name&gt;&lt;/ProductRequest&gt;"
     * curl -X POST .../api/dto/echo -H "Content-Type: text/plain" -d "abc"   ⇒ 415
     * </pre>
     */
    @PostMapping(path = "/echo",
            consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE},
            produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public ProductRequest echo(@RequestBody ProductRequest request) {
        return request;
    }

    /** Trưng bày các annotation Jackson – xem {@link JacksonShowcase}. */
    @GetMapping("/jackson")
    public JacksonShowcase jackson() {
        return new JacksonShowcase(
                "MacBook Pro 14",
                LocalDate.of(2026, 10, 30),
                LocalDateTime.of(2026, 11, 28, 10, 15, 30),
                new BigDecimal("1299.00"),
                "850.00",           // @JsonIgnore ⇒ không xuất hiện
                "s3cr3t",           // WRITE_ONLY ⇒ không xuất hiện
                null,               // NON_NULL ⇒ không xuất hiện
                List.of("apple", "laptop"),
                Map.of("color", "space-gray", "ramGb", 16));
    }
}
