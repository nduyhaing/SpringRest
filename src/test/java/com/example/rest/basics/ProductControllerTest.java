package com.example.rest.basics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.util.List;

import com.example.rest.dto.ProductRequest;
import com.example.rest.error.ProductNotFoundException;
import com.example.rest.store.Category;
import com.example.rest.store.Product;
import com.example.rest.store.ProductService;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Test "lát cắt" (slice) tầng web với {@code @WebMvcTest}.
 *
 * <p>{@code @WebMvcTest(ProductController.class)} chỉ nạp những gì thuộc Spring MVC: controller được
 * chỉ định, {@code @RestControllerAdvice}, {@code WebMvcConfigurer}, Filter, Converter, Jackson...
 * KHÔNG nạp service, repository, database ⇒ test chạy nhanh. Phụ thuộc của controller được thay bằng
 * mock qua {@code @MockitoBean} (Spring Framework 6.2+, thay cho {@code @MockBean} đã bị loại bỏ ở Boot 4).
 *
 * <p>{@link MockMvcTester} (Spring 6.2+): API AssertJ cho MockMvc – không cần {@code perform(...).andExpect(...)}
 * và static import {@code status()}, {@code jsonPath()}. Request không đi qua mạng: MockMvc gọi thẳng
 * {@code DispatcherServlet} với request/response giả lập.
 */
@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ProductService productService;

    private static Product product(long id, String sku, String name, int stock) {
        Product p = new Product(sku, name, "mô tả", Category.LAPTOP, new BigDecimal("1999.00"), stock);
        ReflectionTestUtils.setField(p, "id", id);       // id do DB sinh – trong test tự gán
        ReflectionTestUtils.setField(p, "version", 0L);
        return p;
    }

    @Test
    void getReturnsProductAsJson() {
        given(productService.get(1L)).willReturn(product(1, "LAP-0001", "MacBook Pro 14", 5));

        assertThat(mvc.get().uri("/api/products/1"))
                .hasStatusOk()
                .hasContentType(MediaType.APPLICATION_JSON)
                .bodyJson()
                .hasPathSatisfying("$.name", v -> assertThat(v).asString().isEqualTo("MacBook Pro 14"))
                .hasPathSatisfying("$.price", v -> assertThat(v).asString().isEqualTo("1999.00")) // @JsonFormat(STRING)
                .hasPathSatisfying("$.in_stock", v -> assertThat(v).isEqualTo(true));              // @JsonProperty
    }

    @Test
    void getUnknownProductReturnsProblemDetail404() {
        given(productService.get(99L)).willThrow(new ProductNotFoundException(99));

        assertThat(mvc.get().uri("/api/products/99"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .hasPathSatisfying("$.title", v -> assertThat(v).asString().isEqualTo("Không tìm thấy sản phẩm"))
                .hasPathSatisfying("$.type", v -> assertThat(v).asString().endsWith("/product-not-found"))
                .hasPathSatisfying("$.productId", v -> assertThat(v).isEqualTo(99))
                .hasPathSatisfying("$.instance", v -> assertThat(v).asString().isEqualTo("/api/products/99"));
    }

    @Test
    void nonNumericIdDoesNotMatchRegexAndReturns404() {
        assertThat(mvc.get().uri("/api/products/abc")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void createReturns201WithLocationHeader() {
        given(productService.create(any(ProductRequest.class))).willReturn(product(31, "LAP-0100", "Laptop mới", 3));

        assertThat(mvc.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"sku":"LAP-0100","name":"Laptop mới","category":"LAPTOP","price":999.99,"stock":3}
                        """))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "http://localhost/api/products/31")
                .hasHeader("ETag", "\"0\"")
                .bodyJson()
                .hasPathSatisfying("$.id", v -> assertThat(v).isEqualTo(31));
    }

    @Test
    void createWithInvalidBodyReturns400WithFieldErrors() {
        assertThat(mvc.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"sku":"XYZ-1","name":"","category":null,"price":-5,"stock":-1}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .hasPathSatisfying("$.title", v -> assertThat(v).asString().isEqualTo("Dữ liệu không hợp lệ"))
                .hasPathSatisfying("$.errors[*].field", v -> assertThat(v).asArray()
                        .contains("sku", "name", "category", "price", "stock"));
    }

    @Test
    void validationGroupOnUpdateRejectsSku() {
        assertThat(mvc.put().uri("/api/products/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"sku":"LAP-0001","name":"Đổi tên","category":"LAPTOP","price":10,"stock":1}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.errors[0].field", v -> assertThat(v).asString().isEqualTo("sku"))
                .hasPathSatisfying("$.errors[0].message", v -> assertThat(v).asString().isEqualTo("Không được đổi SKU khi cập nhật"));
    }

    @Test
    void malformedJsonReturns400() {
        assertThat(mvc.post().uri("/api/products").contentType(MediaType.APPLICATION_JSON).content("{ not json"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .hasPathSatisfying("$.title", v -> assertThat(v).asString().isEqualTo("Body không hợp lệ"));
    }

    @Test
    void wrongContentTypeReturns415() {
        assertThat(mvc.post().uri("/api/products").contentType(MediaType.TEXT_PLAIN).content("abc"))
                .hasStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void deleteReturns204() {
        assertThat(mvc.delete().uri("/api/products/5")).hasStatus(HttpStatus.NO_CONTENT);
        verify(productService).delete(eq(5L));
    }

    @Test
    void listCanBeRenderedAsCsvOrXml() {
        given(productService.findAll(null)).willReturn(List.of(product(1, "LAP-0001", "Máy, tính", 1)));

        assertThat(mvc.get().uri("/api/products").accept("text/csv"))
                .hasStatusOk()
                .bodyText()
                .contains("id,sku,name")
                .contains("\"Máy, tính\""); // giá trị có dấu phẩy được bọc trong nháy kép

        given(productService.get(1L)).willReturn(product(1, "LAP-0001", "MacBook", 1));
        assertThat(mvc.get().uri("/api/products/1").accept(MediaType.APPLICATION_XML))
                .hasStatusOk()
                .bodyText()
                .contains("<product>")
                .contains("<name>MacBook</name>");
    }

    @Test
    void optionsListsAllowedMethods() {
        assertThat(mvc.options().uri("/api/products"))
                .hasStatusOk()
                .headers().hasHeaderSatisfying("Allow", values -> assertThat(values.get(0)).contains("GET", "POST"));
    }
}
