package com.example.rest.paging;

import java.util.List;

import com.example.rest.dto.ProductMapper;
import com.example.rest.dto.ProductResponse;
import com.example.rest.store.ProductService;
import org.springdoc.core.annotations.ParameterObject;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 5: Phân trang, sắp xếp, lọc.
 *
 * <h2>{@link Pageable} được tạo từ query param thế nào?</h2>
 * Spring Data Web (Boot tự bật) đăng ký {@code PageableHandlerMethodArgumentResolver}:
 * <ul>
 *   <li>{@code ?page=2} – số trang, <b>bắt đầu từ 0</b> (đổi bằng {@code spring.data.web.pageable.one-indexed-parameters}).</li>
 *   <li>{@code ?size=5} – số phần tử/trang (tối đa {@code spring.data.web.pageable.max-page-size} – chống client xin 1 triệu dòng).</li>
 *   <li>{@code ?sort=price,desc&sort=name} – sắp xếp nhiều cột; mặc định {@code asc}.</li>
 *   <li>{@code @PageableDefault}/{@code @SortDefault} – giá trị khi client không gửi.</li>
 * </ul>
 *
 * <h2>Serialize {@code Page} ra JSON – PagedModel</h2>
 * Trả thẳng {@code PageImpl} ra JSON là "rò rỉ" cấu trúc nội bộ không ổn định (pageable, sort,
 * numberOfElements...). Spring Data 3.3+ khuyến nghị {@link PagedModel}: JSON ổn định dạng
 * <pre>{ "content": [...], "page": { "size": 5, "number": 0, "totalElements": 30, "totalPages": 6 } }</pre>
 * Có 2 cách: (1) bọc thủ công {@code new PagedModel<>(page)}; (2) đặt
 * {@code spring.data.web.pageable.serialization-mode=via-dto} ⇒ mọi {@code Page} trả về được tự
 * chuyển sang PagedModel (đã bật trong application.properties).
 */
@RestController
@RequestMapping("/api/catalog/products")
public class CatalogController {

    private final ProductService productService;

    public CatalogController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Trả {@code Page} – nhờ {@code serialization-mode=via-dto} vẫn ra JSON dạng PagedModel.
     * <pre>
     * curl "localhost:18082/api/catalog/products?category=LAPTOP&amp;sort=price,desc&amp;size=3&amp;page=0"
     * curl "localhost:18082/api/catalog/products?minPrice=10&amp;maxPrice=50&amp;inStock=true"
     * curl "localhost:18082/api/catalog/products?sort=khongCo"         ⇒ 400 (thuộc tính sort không tồn tại)
     * curl "localhost:18082/api/catalog/products?minPrice=9&amp;maxPrice=1" ⇒ 400 (ràng buộc chéo)
     * </pre>
     * {@code @ParameterObject} (springdoc): hiển thị page/size/sort và các field của filter thành
     * từng query param riêng trên Swagger UI.
     */
    @GetMapping
    public Page<ProductResponse> search(@ParameterObject @Valid @ModelAttribute ProductFilter filter,
                                        @ParameterObject @PageableDefault(size = 5, sort = "id") Pageable pageable) {
        return productService.search(filter.toSpecification(), pageable).map(ProductMapper::toResponse);
    }

    /** Cách (1): bọc thủ công thành {@link PagedModel} – kiểu trả về tường minh, không phụ thuộc cấu hình. */
    @GetMapping("/paged-model")
    public PagedModel<ProductResponse> pagedModel(@ParameterObject @Valid @ModelAttribute ProductFilter filter,
                                                  @ParameterObject
                                                  @SortDefault.SortDefaults({
                                                          @SortDefault(sort = "category"),
                                                          @SortDefault(sort = "price", direction = Sort.Direction.DESC)})
                                                  Pageable pageable) {
        return new PagedModel<>(productService.search(filter.toSpecification(), pageable).map(ProductMapper::toResponse));
    }

    /**
     * {@link Slice}: không đếm tổng (không có {@code totalElements/totalPages}), chỉ biết "còn trang
     * sau không" ⇒ rẻ hơn với bảng lớn; hợp với "infinite scroll" / nút "Xem thêm".
     * Slice không được PagedModel hỗ trợ nên ta tự map sang record {@link SliceResponse}.
     */
    @GetMapping("/slice")
    public SliceResponse<ProductResponse> slice(@ParameterObject @PageableDefault(size = 5, sort = "name") Pageable pageable) {
        Slice<ProductResponse> slice = productService.slice(pageable).map(ProductMapper::toResponse);
        return new SliceResponse<>(slice.getContent(), slice.getNumber(), slice.getSize(), slice.hasNext());
    }

    /** DTO cho Slice. */
    public record SliceResponse<T>(List<T> content, int page, int size, boolean hasNext) {
    }
}
