package com.example.rest.hateoas;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import com.example.rest.dto.ProductMapper;
import com.example.rest.dto.ProductResponse;
import com.example.rest.store.Product;
import com.example.rest.validation.OrderController;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

/**
 * Chuyển {@link Product} ⇒ {@code EntityModel<ProductResponse>} (dữ liệu + link).
 *
 * <p>{@link RepresentationModelAssembler} gom logic "thêm link nào cho tài nguyên này" vào một chỗ,
 * dùng lại cho cả endpoint 1 phần tử lẫn danh sách / trang.
 *
 * <p>{@code linkTo(methodOn(Controller.class).method(args))}: tạo URL bằng cách "gọi thử" method
 * controller trên một proxy – Spring đọc {@code @RequestMapping} để dựng URL. Ưu điểm: đổi path
 * trong controller thì link tự đổi theo, không hard-code chuỗi URL.
 *
 * <p><b>Link có điều kiện</b> là sức mạnh thật sự của HATEOAS: link {@code order} chỉ xuất hiện khi
 * còn hàng ⇒ client không cần tự biết quy tắc "hết hàng thì không đặt được", chỉ cần xem có link không.
 */
@Component
public class ProductModelAssembler implements RepresentationModelAssembler<Product, EntityModel<ProductResponse>> {

    @Override
    public EntityModel<ProductResponse> toModel(Product product) {
        EntityModel<ProductResponse> model = EntityModel.of(ProductMapper.toResponse(product),
                linkTo(methodOn(HateoasProductController.class).one(product.getId())).withSelfRel(),
                linkTo(methodOn(HateoasProductController.class).all(null, null)).withRel("products"),
                linkTo(methodOn(HateoasProductController.class).byCategory(product.getCategory())).withRel("same-category"));
        if (product.getStock() > 0) {
            // trỏ tới endpoint tạo đơn hàng (POST /api/orders) của controller khác
            model.add(linkTo(methodOn(OrderController.class).create(null))
                    .withRel("order").withTitle("Đặt mua sản phẩm này (POST)"));
        }
        return model;
    }
}
