package com.example.rest.hateoas;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import com.example.rest.dto.ProductResponse;
import com.example.rest.store.Category;
import com.example.rest.store.Product;
import com.example.rest.store.ProductService;
import com.example.rest.store.ProductSpecifications;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 6: HATEOAS (Hypermedia As The Engine Of Application State) với Spring HATEOAS 3.x.
 *
 * <p><b>Ý tưởng:</b> response không chỉ có dữ liệu mà còn có <i>link</i> tới các hành động/tài
 * nguyên liên quan. Client "đi theo link" thay vì tự ghép URL – server đổi URL thì client không vỡ.
 * Đây là mức 3 (cao nhất) trong mô hình trưởng thành REST của Richardson.
 *
 * <p><b>Định dạng HAL</b> ({@code application/hal+json}) – Boot tự cấu hình khi có
 * {@code spring-boot-starter-hateoas}:
 * <pre>
 * {
 *   "id": 1, "name": "...",
 *   "_links": {
 *     "self":  { "href": "http://localhost:18082/api/hateoas/products/1" },
 *     "order": { "href": "http://localhost:18082/api/orders", "title": "Đặt mua..." }
 *   }
 * }
 * </pre>
 *
 * <ul>
 *   <li>{@link EntityModel} – bọc 1 đối tượng + link.</li>
 *   <li>{@link CollectionModel} – bọc danh sách + link (phần tử nằm trong {@code _embedded}).</li>
 *   <li>{@link PagedModel} (của HATEOAS, khác {@code org.springframework.data.web.PagedModel}) –
 *       danh sách + thông tin trang + link {@code first/prev/next/last}.
 *       {@link PagedResourcesAssembler} (Spring Data) tạo nó từ {@code Page}.</li>
 * </ul>
 *
 * <p><b>Khi nào dùng?</b> API công khai lâu dài, nhiều loại client, workflow có trạng thái
 * (đơn hàng: link "pay"/"cancel" chỉ có khi hợp lệ). API nội bộ đơn giản thường không cần.
 */
@RestController
@RequestMapping("/api/hateoas")
public class HateoasProductController {

    private final ProductService productService;
    private final ProductModelAssembler assembler;

    public HateoasProductController(ProductService productService, ProductModelAssembler assembler) {
        this.productService = productService;
        this.assembler = assembler;
    }

    /** "Cửa vào" API: client chỉ cần biết URL này, mọi URL khác lấy từ link. {@code curl localhost:18082/api/hateoas} */
    @GetMapping
    public RepresentationModel<?> root() {
        RepresentationModel<?> root = new RepresentationModel<>();
        root.add(linkTo(methodOn(HateoasProductController.class).root()).withSelfRel());
        root.add(linkTo(methodOn(HateoasProductController.class).all(null, null)).withRel("products"));
        for (Category c : Category.values()) {
            root.add(linkTo(methodOn(HateoasProductController.class).byCategory(c)).withRel("category-" + c.name().toLowerCase()));
        }
        return root;
    }

    /** {@code curl localhost:18082/api/hateoas/products/1} */
    @GetMapping("/products/{id}")
    public EntityModel<ProductResponse> one(@PathVariable Long id) {
        return assembler.toModel(productService.get(id));
    }

    /**
     * Trang có link điều hướng: {@code curl "localhost:18082/api/hateoas/products?page=1&size=3"}
     * ⇒ {@code _embedded.productResponseList[]}, {@code _links.first/prev/self/next/last}, {@code page{}}.
     */
    @GetMapping("/products")
    public PagedModel<EntityModel<ProductResponse>> all(@PageableDefault(size = 5, sort = "id") Pageable pageable,
                                                        PagedResourcesAssembler<Product> pagedAssembler) {
        var page = productService.search(ProductSpecifications.allOf(), pageable);
        return pagedAssembler.toModel(page, assembler);
    }

    /** CollectionModel: {@code curl localhost:18082/api/hateoas/products/category/BOOK} */
    @GetMapping("/products/category/{category}")
    public CollectionModel<EntityModel<ProductResponse>> byCategory(@PathVariable Category category) {
        return assembler.toCollectionModel(productService.findAll(category))
                .add(linkTo(methodOn(HateoasProductController.class).byCategory(category)).withSelfRel());
    }
}
