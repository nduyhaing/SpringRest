package com.example.rest.validation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 3: validation trực tiếp trên tham số {@code @PathVariable}, {@code @RequestParam},
 * {@code @RequestHeader} – <b>built-in method validation của Spring MVC 6.1+</b>.
 *
 * <p>Controller này KHÔNG có {@code @Validated} ở class. Spring MVC thấy tham số có annotation ràng
 * buộc ({@code @Min}, {@code @Pattern}...) ⇒ tự chạy method validation trước khi gọi method. Vi phạm
 * ⇒ {@code HandlerMethodValidationException} (là một {@code ResponseStatusException} 400) ⇒ advice
 * trả ProblemDetail có {@code errors[]}.
 *
 * <p>So sánh với {@link LegacyValidatedController} (có {@code @Validated} ở class ⇒ đi qua AOP ⇒
 * {@code ConstraintViolationException}). Tài liệu Spring khuyên: bỏ {@code @Validated} khỏi controller
 * để dùng cơ chế built-in (lỗi được tích hợp với ProblemDetail, MessageSource...).
 */
@RestController
@RequestMapping("/api/validation")
public class ValidationDemoController {

    private final PriceCalculator priceCalculator;

    public ValidationDemoController(PriceCalculator priceCalculator) {
        this.priceCalculator = priceCalculator;
    }

    /**
     * {@code curl "localhost:18082/api/validation/items/0?limit=500"}  ⇒ 400 với 2 lỗi (id, limit)
     * {@code curl "localhost:18082/api/validation/items/5?limit=10"}   ⇒ 200
     */
    @GetMapping("/items/{id}")
    public Map<String, Object> item(@PathVariable @Min(value = 1, message = "id phải >= 1") long id,
                                    @RequestParam(defaultValue = "20") @Max(value = 100, message = "limit tối đa 100") int limit,
                                    @RequestHeader(name = "X-Tenant", defaultValue = "shop-01")
                                    @Pattern(regexp = "shop-\\d{2}", message = "X-Tenant phải dạng shop-NN") String tenant) {
        return Map.of("id", id, "limit", limit, "tenant", tenant);
    }

    /**
     * Validate phần tử của List nhận từ query param:
     * {@code curl "localhost:18082/api/validation/notify?emails=a@x.vn&emails=sai-email"} ⇒ 400.
     */
    @GetMapping("/notify")
    public Map<String, Object> notify(@RequestParam @Size(max = 3, message = "Tối đa 3 email") List<@Email(message = "Email không hợp lệ") String> emails) {
        return Map.of("sentTo", emails);
    }

    /**
     * Validate một List trong body: {@code List<@Valid OrderLineRequest>}. Vì kiểu tham số là
     * List (không phải bean), Spring dùng method validation thay vì {@code MethodArgumentNotValidException}.
     */
    @PostMapping("/lines")
    public Map<String, Object> lines(@RequestBody @Size(min = 1, message = "Cần ít nhất 1 dòng") List<@Valid OrderLineRequest> lines) {
        return Map.of("count", lines.size());
    }

    /**
     * Gọi service có method validation qua AOP ({@link PriceCalculator}).
     * {@code curl "localhost:18082/api/validation/price?unitPrice=10&quantity=0&discount=80"}
     * ⇒ 400 từ {@code ConstraintViolationException} (2 lỗi: quantity, discountPercent).
     */
    @GetMapping("/price")
    public Map<String, Object> price(@RequestParam BigDecimal unitPrice,
                                     @RequestParam int quantity,
                                     @RequestParam(defaultValue = "0") int discount) {
        return Map.of("total", priceCalculator.calculate(unitPrice, quantity, discount));
    }

    /** Header bắt buộc + không rỗng: {@code curl -H "X-Reason;" ...} (header rỗng) ⇒ 400. */
    @GetMapping("/reason")
    public Map<String, String> reason(@RequestHeader("X-Reason") @NotBlank String reason) {
        return Map.of("reason", reason);
    }
}
