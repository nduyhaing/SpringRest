package com.example.rest.basics;

import java.net.URI;
import java.util.List;

import com.example.rest.dto.ProductMapper;
import com.example.rest.dto.ProductPatchRequest;
import com.example.rest.dto.ProductRequest;
import com.example.rest.dto.ProductResponse;
import com.example.rest.store.Category;
import com.example.rest.store.Product;
import com.example.rest.store.ProductService;
import com.example.rest.validation.OnCreate;
import com.example.rest.validation.OnUpdate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * FEATURE 1: CRUD REST cơ bản cho tài nguyên {@code /api/products}.
 *
 * <h2>Các annotation chính</h2>
 * <ul>
 *   <li><b>{@code @RestController}</b> = {@code @Controller} + {@code @ResponseBody}: giá trị trả về
 *       của method được ghi thẳng vào body response qua {@code HttpMessageConverter} (JSON/XML...),
 *       không đi qua view template.</li>
 *   <li><b>{@code @RequestMapping("/api/products")}</b> ở class: tiền tố URL chung cho mọi method.</li>
 *   <li><b>{@code @GetMapping/@PostMapping/@PutMapping/@PatchMapping/@DeleteMapping}</b>: viết tắt
 *       của {@code @RequestMapping(method = ...)}.</li>
 * </ul>
 *
 * <h2>Ngữ nghĩa HTTP method &amp; status code (best practice)</h2>
 * <table border="1">
 *   <tr><th>Method</th><th>Ý nghĩa</th><th>Safe</th><th>Idempotent</th><th>Status thành công</th></tr>
 *   <tr><td>GET</td><td>đọc</td><td>✔</td><td>✔</td><td>200 OK</td></tr>
 *   <tr><td>POST</td><td>tạo mới (server cấp id)</td><td>✘</td><td>✘</td><td>201 Created + Location</td></tr>
 *   <tr><td>PUT</td><td>thay thế toàn bộ</td><td>✘</td><td>✔</td><td>200 OK (hoặc 204)</td></tr>
 *   <tr><td>PATCH</td><td>sửa một phần</td><td>✘</td><td>✘ (thường)</td><td>200 OK</td></tr>
 *   <tr><td>DELETE</td><td>xoá</td><td>✘</td><td>✔</td><td>204 No Content</td></tr>
 * </table>
 * <i>Safe</i> = không thay đổi dữ liệu. <i>Idempotent</i> = gọi N lần cho kết quả trạng thái như gọi 1 lần
 * (client/proxy được phép tự retry an toàn).
 *
 * <h2>HEAD và OPTIONS</h2>
 * Spring MVC tự hỗ trợ: mọi {@code @GetMapping} trả lời được HEAD (chỉ header, không body) và
 * OPTIONS tự trả header {@code Allow} liệt kê các method hợp lệ của URL đó. Thử:
 * {@code curl -I localhost:18082/api/products/1} và {@code curl -i -X OPTIONS localhost:18082/api/products}.
 */
@Tag(name = "Products (basics)", description = "CRUD cơ bản cho sản phẩm")
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    /** Constructor injection: không cần {@code @Autowired} khi chỉ có 1 constructor. */
    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * GET danh sách. {@code @RequestParam(required = false)}: param tuỳ chọn, không gửi ⇒ {@code null}.
     * Kiểu trả về {@code List<ProductResponse>} ⇒ mặc định 200 OK. Gửi {@code Accept: text/csv} để
     * nhận CSV (converter tự viết – package crosscutting).
     */
    @Operation(summary = "Danh sách sản phẩm", description = "Lọc tuỳ chọn theo danh mục")
    @GetMapping
    public List<ProductResponse> list(@RequestParam(required = false) Category category) {
        return productService.findAll(category).stream().map(ProductMapper::toResponse).toList();
    }

    /**
     * GET một sản phẩm. {@code {id:\\d+}} là <b>regex trên path variable</b>: chỉ khớp chữ số, nên
     * {@code /api/products/abc} không khớp mapping này ⇒ 404 thay vì lỗi convert 400.
     * Không tìm thấy ⇒ service ném {@code ProductNotFoundException} ⇒ 404 ProblemDetail.
     */
    @Operation(summary = "Lấy sản phẩm theo id")
    @ApiResponse(responseCode = "200", description = "Tìm thấy")
    @ApiResponse(responseCode = "404", description = "Không tồn tại (application/problem+json)")
    @GetMapping("/{id:\\d+}")
    public ProductResponse get(@PathVariable long id) {
        return ProductMapper.toResponse(productService.get(id));
    }

    /** Regex phức tạp hơn: SKU dạng {@code ABC-1234}. {@code /api/products/sku/lap-1} ⇒ 404. */
    @GetMapping("/sku/{sku:[A-Z]{3}-\\d{4}}")
    public ProductResponse getBySku(@PathVariable String sku) {
        return ProductMapper.toResponse(productService.getBySku(sku));
    }

    /**
     * POST tạo mới ⇒ <b>201 Created</b> + header <b>Location</b> trỏ tới tài nguyên vừa tạo.
     *
     * <ul>
     *   <li>{@code @RequestBody}: đọc body JSON thành record nhờ Jackson.</li>
     *   <li>{@code @Validated(OnCreate.class)}: chạy Bean Validation với nhóm OnCreate (SKU bắt buộc).
     *       Sai ⇒ {@code MethodArgumentNotValidException} ⇒ 400 ProblemDetail có danh sách lỗi.</li>
     *   <li>{@link ServletUriComponentsBuilder#fromCurrentRequest()}: lấy URL của request hiện tại
     *       ({@code http://localhost:18082/api/products}) rồi nối {@code /{id}} ⇒ không hard-code host/port,
     *       chạy đúng cả sau reverse proxy (kết hợp {@code server.forward-headers-strategy}).</li>
     * </ul>
     */
    @Operation(summary = "Tạo sản phẩm", description = "Trả 201 + Location")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> create(@Validated(OnCreate.class) @RequestBody ProductRequest request) {
        Product saved = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location)          // 201 + Location
                .eTag(String.valueOf(saved.getVersion())) // kèm ETag để client sửa tiếp với If-Match
                .body(ProductMapper.toResponse(saved));
    }

    /**
     * PUT thay thế toàn bộ. Nhóm {@link OnUpdate}: SKU phải bỏ trống (không được đổi).
     * PUT là idempotent: gửi lại cùng body nhiều lần ⇒ kết quả như nhau.
     */
    @PutMapping(path = "/{id:\\d+}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> replace(@PathVariable long id,
            @Validated(OnUpdate.class) @RequestBody ProductRequest request) {
        Product updated = productService.replace(id, request, null);
        return ResponseEntity.ok()
                .eTag(String.valueOf(updated.getVersion()))
                .body(ProductMapper.toResponse(updated));
    }

    /**
     * PATCH cập nhật một phần. Nhận cả {@code application/json} và {@code application/merge-patch+json}
     * (media type chuẩn của JSON Merge Patch). {@code @Valid} = validation nhóm Default.
     */
    @PatchMapping(path = "/{id:\\d+}", consumes = {MediaType.APPLICATION_JSON_VALUE, "application/merge-patch+json"})
    public ProductResponse patch(@PathVariable long id, @Valid @RequestBody ProductPatchRequest request) {
        return ProductMapper.toResponse(productService.patch(id, request));
    }

    /**
     * DELETE ⇒ <b>204 No Content</b> (thành công, không có body). {@code @ResponseStatus} đặt status
     * cho method trả {@code void}. Cách khác: trả {@code ResponseEntity.noContent().build()}.
     */
    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        productService.delete(id);
    }
}
