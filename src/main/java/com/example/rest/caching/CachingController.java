package com.example.rest.caching;

import java.time.Duration;
import java.util.List;

import com.example.rest.dto.ProductMapper;
import com.example.rest.dto.ProductRequest;
import com.example.rest.dto.ProductResponse;
import com.example.rest.store.Product;
import com.example.rest.store.ProductService;
import com.example.rest.validation.OnUpdate;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;

/**
 * FEATURE 8: HTTP caching &amp; optimistic concurrency.
 *
 * <h2>Hai loại cache HTTP</h2>
 * <ol>
 *   <li><b>Cache theo thời gian</b> – header {@code Cache-Control: max-age=60}: trong 60 giây client/proxy
 *       dùng bản đã lưu, KHÔNG gọi server.</li>
 *   <li><b>Cache có kiểm tra lại (conditional request)</b> – server gửi "validator":
 *       <ul>
 *         <li>{@code ETag: "3"} – "dấu vân tay" của phiên bản tài nguyên;</li>
 *         <li>{@code Last-Modified: <ngày giờ>}.</li>
 *       </ul>
 *       Lần sau client hỏi kèm {@code If-None-Match: "3"} / {@code If-Modified-Since: ...}. Không đổi
 *       ⇒ server trả <b>304 Not Modified</b> không có body ⇒ tiết kiệm băng thông (và có thể cả CPU/DB).</li>
 * </ol>
 *
 * <h2>Ba cách làm ETag trong Spring</h2>
 * <ul>
 *   <li>{@link #withResponseEntity} – đặt {@code eTag()/lastModified()} trên {@code ResponseEntity};
 *       Spring TỰ so với {@code If-None-Match} và trả 304. Vẫn phải đọc DB + dựng DTO.</li>
 *   <li>{@link #manualCheck} – {@link WebRequest#checkNotModified(String, long)} kiểm tra SỚM, trả
 *       {@code null} nếu không đổi ⇒ bỏ qua việc serialize (hữu ích khi dựng response tốn kém).</li>
 *   <li>{@code ShallowEtagHeaderFilter} ({@link CachingConfig}) – tính MD5 của body sau khi ghi xong.
 *       Không cần sửa code nhưng KHÔNG tiết kiệm CPU server (vẫn tạo body đầy đủ), chỉ tiết kiệm băng thông.</li>
 * </ul>
 *
 * <h2>Optimistic concurrency với If-Match</h2>
 * {@link #update}: PUT bắt buộc kèm {@code If-Match: "<etag>"}. Thiếu ⇒ 428 Precondition Required;
 * không khớp phiên bản hiện tại ⇒ 412 Precondition Failed. Ngăn "lost update" khi 2 người cùng sửa.
 *
 * <p><b>Lưu ý:</b> ETag ở đây lấy từ cột {@code @Version} – coi là "strong" cho mọi biểu diễn. Nếu
 * cùng URL trả nhiều định dạng (JSON/XML) mà cần chuẩn chỉnh, dùng weak ETag {@code W/"3"} hoặc
 * thêm định dạng vào ETag.
 */
@RestController
@RequestMapping("/api/cache")
public class CachingController {

    private final ProductService productService;

    public CachingController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * <pre>
     * curl -i localhost:18082/api/cache/products/1                         ⇒ 200, ETag: "0", Last-Modified, Cache-Control
     * curl -i -H 'If-None-Match: "0"' localhost:18082/api/cache/products/1 ⇒ 304 (không body)
     * </pre>
     */
    @GetMapping("/products/{id}")
    public ResponseEntity<ProductResponse> withResponseEntity(@PathVariable long id) {
        Product p = productService.get(id);
        return ResponseEntity.ok()
                .eTag(String.valueOf(p.getVersion()))   // Spring tự thêm dấu nháy kép: "0"
                .lastModified(p.getUpdatedAt())
                // max-age=60: dùng cache 60s; mustRevalidate: hết hạn thì BẮT BUỘC hỏi lại server
                // cachePrivate: chỉ trình duyệt được cache, proxy dùng chung thì không (dữ liệu có thể riêng tư)
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).mustRevalidate().cachePrivate())
                .body(ProductMapper.toResponse(p));
    }

    /**
     * Kiểm tra sớm bằng {@link WebRequest#checkNotModified}: hỗ trợ cả If-None-Match lẫn If-Modified-Since.
     * Trả về {@code true} ⇒ Spring đã đặt status 304 + header; method trả {@code null} là xong.
     * <pre>curl -i -H 'If-None-Match: "0"' localhost:18082/api/cache/products/1/manual</pre>
     */
    @GetMapping("/products/{id}/manual")
    public ProductResponse manualCheck(@PathVariable long id, WebRequest request) {
        Product p = productService.get(id);
        if (request.checkNotModified(String.valueOf(p.getVersion()), p.getUpdatedAt().toEpochMilli())) {
            return null; // 304 – không serialize gì cả
        }
        return ProductMapper.toResponse(p);
    }

    /**
     * Không cache: dữ liệu nhạy cảm/thay đổi liên tục ⇒ {@code Cache-Control: no-store}.
     * {@code curl -i localhost:18082/api/cache/no-store}
     */
    @GetMapping("/no-store")
    public ResponseEntity<List<String>> noStore() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(List.of("số dư tài khoản", "OTP"));
    }

    /**
     * ETag "nông" (MD5 của body) do {@code ShallowEtagHeaderFilter} tính – controller không làm gì đặc biệt.
     * <pre>
     * curl -i localhost:18082/api/cache/shallow/products           ⇒ ETag: "0a1b2c..."
     * curl -i -H 'If-None-Match: "0a1b2c..."' localhost:18082/api/cache/shallow/products ⇒ 304
     * </pre>
     */
    @GetMapping("/shallow/products")
    public List<ProductResponse> shallow() {
        return productService.findAll(null).stream().limit(5).map(ProductMapper::toResponse).toList();
    }

    /**
     * PUT có điều kiện (optimistic concurrency).
     * <pre>
     * curl -i -X PUT localhost:18082/api/cache/products/1 -H "Content-Type: application/json" \
     *      -H 'If-Match: "0"' -d '{"name":"Tên mới","category":"LAPTOP","price":999,"stock":5}'   ⇒ 200, ETag: "1"
     * (gửi lại y hệt với If-Match: "0")                                                          ⇒ 412
     * (bỏ header If-Match)                                                                       ⇒ 428
     * </pre>
     */
    @PutMapping("/products/{id}")
    public ResponseEntity<ProductResponse> update(@PathVariable long id,
                                                  @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
                                                  @Validated(OnUpdate.class) @RequestBody ProductRequest request) {
        if (ifMatch == null) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED,
                    "Cần header If-Match (ETag lấy từ GET) để cập nhật an toàn");
        }
        Product updated = productService.replace(id, request, parseVersion(ifMatch));
        return ResponseEntity.ok()
                .eTag(String.valueOf(updated.getVersion())) // ETag mới cho lần sửa tiếp theo
                .body(ProductMapper.toResponse(updated));
    }

    /** {@code "3"} hoặc {@code W/"3"} ⇒ 3. */
    private static Long parseVersion(String etag) {
        String v = etag.trim();
        if (v.startsWith("W/")) {
            v = v.substring(2);
        }
        v = v.replace("\"", "");
        try {
            return Long.valueOf(v);
        } catch (NumberFormatException e) {
            // ETag không phải số ⇒ chắc chắn không khớp phiên bản nào ⇒ 412
            throw new ResponseStatusException(HttpStatus.PRECONDITION_FAILED, "ETag không hợp lệ: " + etag);
        }
    }
}
