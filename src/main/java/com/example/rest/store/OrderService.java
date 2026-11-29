package com.example.rest.store;

import java.net.URI;
import java.time.Instant;
import java.util.List;

import com.example.rest.error.OutOfStockException;
import com.example.rest.validation.OrderLineRequest;
import com.example.rest.validation.OrderRequest;
import com.example.rest.validation.OrderResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Nghiệp vụ đơn hàng: kiểm tra sản phẩm tồn tại, đủ hàng, trừ kho, lưu đơn.
 *
 * <p>Phân biệt 3 loại lỗi đầu vào (best practice về status code):
 * <ul>
 *   <li><b>400 Bad Request</b> – request sai cú pháp/ràng buộc (email sai, quantity âm...) – do
 *       Bean Validation phát hiện TRƯỚC khi vào service.</li>
 *   <li><b>422 Unprocessable Content</b> – cú pháp đúng nhưng vi phạm quy tắc nghiệp vụ (SKU hợp lệ
 *       về định dạng nhưng không tồn tại trong kho).</li>
 *   <li><b>409 Conflict</b> – xung đột với trạng thái hiện tại (không đủ tồn kho).</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    /** Cả method chạy trong 1 transaction: lỗi ở dòng hàng thứ 3 ⇒ rollback việc trừ kho của dòng 1, 2. */
    @Transactional
    public OrderResponse create(OrderRequest request) {
        var addr = request.shippingAddress();
        CustomerOrder order = new CustomerOrder(request.customerEmail(),
                new ShippingAddress(addr.street(), addr.city(), addr.zipCode()), request.note());
        for (OrderLineRequest line : request.lines()) {
            Product product = productRepository.findBySku(line.sku())
                    .orElseThrow(() -> unknownSku(line.sku()));
            if (product.getStock() < line.quantity()) {
                throw new OutOfStockException(product.getSku(), line.quantity(), product.getStock());
            }
            product.setStock(product.getStock() - line.quantity()); // entity managed ⇒ tự UPDATE khi commit
            order.addLine(new OrderLine(product.getSku(), line.quantity(), product.getPrice()));
        }
        return OrderResponse.from(orderRepository.save(order));
    }

    public OrderResponse get(long id) {
        return orderRepository.findById(id)
                .map(OrderResponse::from)
                // ResponseStatusException: cách nhanh nhất khi không cần class exception riêng
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng " + id));
    }

    public List<OrderResponse> createdBetween(Instant from, Instant to) {
        return orderRepository.findByCreatedAtBetweenOrderByCreatedAtAsc(from, to).stream()
                .map(OrderResponse::from).toList();
    }

    private static ErrorResponseException unknownSku(String sku) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
                "SKU " + sku + " đúng định dạng nhưng không có trong danh mục sản phẩm");
        pd.setType(URI.create("https://api.example.com/problems/unknown-sku"));
        pd.setTitle("SKU không tồn tại");
        pd.setProperty("sku", sku);
        return new ErrorResponseException(HttpStatus.UNPROCESSABLE_CONTENT, pd, null);
    }
}
