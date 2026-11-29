package com.example.rest.validation;

import java.net.URI;

import com.example.rest.store.OrderService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * FEATURE 3: validation cho request lồng nhau (đơn hàng).
 *
 * <p>{@code @Valid @RequestBody OrderRequest}: Spring đọc JSON ⇒ chạy Bean Validation (cascade vào
 * {@code shippingAddress} và từng phần tử {@code lines}) ⇒ nếu có lỗi ném
 * {@code MethodArgumentNotValidException} ⇒ {@code GlobalExceptionHandler} trả 400 kèm danh sách
 * {@code errors[]} với đường dẫn như {@code lines[0].quantity}, {@code shippingAddress.zipCode}.
 *
 * <p>{@code @Valid} (chuẩn Jakarta) vs {@code @Validated} (của Spring): trên tham số controller cả hai
 * đều kích hoạt validation; {@code @Validated} thêm khả năng chọn <i>validation group</i>.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request) {
        OrderResponse created = orderService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable long id) {
        return orderService.get(id);
    }
}
