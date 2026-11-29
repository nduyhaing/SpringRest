package com.example.rest.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.rest.store.OrderService;
import com.example.rest.store.OrderStatus;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Test validation: nested ({@code @Valid} lồng nhau), ràng buộc chéo ({@code @AssertTrue}),
 * custom constraint ({@code @Sku}) và method validation trên {@code @PathVariable}/{@code @RequestParam}.
 * Mọi lỗi phải ra ProblemDetail 400 với mảng {@code errors}.
 */
@WebMvcTest({OrderController.class, ValidationDemoController.class})
class ValidationWebTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private PriceCalculator priceCalculator;

    @Test
    void nestedObjectsAndListElementsAreValidated() {
        assertThat(mvc.post().uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "customerEmail": "khong-phai-email",
                          "shippingAddress": {"street": "1 Lê Lợi", "city": "", "zipCode": "12"},
                          "lines": [ {"sku": "LAP-0001", "quantity": 0}, {"sku": "ZZZ-0001", "quantity": 1} ]
                        }
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .hasPathSatisfying("$.errors[*].field", v -> assertThat(v).asArray().contains(
                        "customerEmail",
                        "shippingAddress.city",
                        "shippingAddress.zipCode",
                        "lines[0].quantity",
                        "lines[1].sku")); // @Sku: tiền tố ZZZ không thuộc danh mục nào
    }

    @Test
    void crossFieldConstraintRejectsDuplicateSkus() {
        assertThat(mvc.post().uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "customerEmail": "an@example.com",
                          "shippingAddress": {"street": "1 Lê Lợi", "city": "HCM", "zipCode": "700000"},
                          "lines": [ {"sku": "LAP-0001", "quantity": 1}, {"sku": "LAP-0001", "quantity": 2} ]
                        }
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.errors[0].field", v -> assertThat(v).asString().isEqualTo("skusUnique"));
    }

    @Test
    void validOrderReturns201() {
        given(orderService.create(any())).willReturn(new OrderResponse(7L, "an@example.com", OrderStatus.NEW,
                new AddressRequest("1 Lê Lợi", "HCM", "700000"),
                List.of(new OrderResponse.Line("LAP-0001", 1, new BigDecimal("1999.00"))),
                new BigDecimal("1999.00"), null, Instant.now()));

        assertThat(mvc.post().uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "customerEmail": "an@example.com",
                          "shippingAddress": {"street": "1 Lê Lợi", "city": "HCM", "zipCode": "700000"},
                          "lines": [ {"sku": "LAP-0001", "quantity": 1} ]
                        }
                        """))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "http://localhost/api/orders/7");
    }

    @Test
    void builtInMethodValidationOnPathVariableAndRequestParam() {
        assertThat(mvc.get().uri("/api/validation/items/0?limit=500"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.errors[*].field", v -> assertThat(v).asArray().containsExactlyInAnyOrder("id", "limit"));

        assertThat(mvc.get().uri("/api/validation/items/5?limit=10")).hasStatusOk();
    }

    @Test
    void listElementConstraintsOnRequestParam() {
        assertThat(mvc.get().uri("/api/validation/notify?emails=a@x.vn&emails=sai-email"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.errors[0].message", v -> assertThat(v).asString().isEqualTo("Email không hợp lệ"));
    }
}
