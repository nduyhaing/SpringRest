package com.example.rest.validation;

import java.util.Map;

import jakarta.validation.constraints.Min;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 3: cách <b>cũ</b> (trước Spring 6.1) để validate {@code @PathVariable}/{@code @RequestParam}:
 * đặt {@code @Validated} ở class controller.
 *
 * <p>Khi đó controller bị bọc proxy AOP giống {@link PriceCalculator}; vi phạm ném
 * {@code ConstraintViolationException} (không phải exception của Spring MVC) – bạn phải tự
 * map thành 400 (xem {@code GlobalExceptionHandler#handleConstraintViolation}), nếu không sẽ là 500.
 *
 * <p>{@code curl localhost:18082/api/validation/legacy/0} ⇒ 400 (errors[0].field = "legacy.id").
 */
@Validated
@RestController
@RequestMapping("/api/validation/legacy")
public class LegacyValidatedController {

    @GetMapping("/{id}")
    public Map<String, Object> legacy(@PathVariable @Min(1) long id) {
        return Map.of("id", id);
    }
}
