package com.example.rest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Test tích hợp đầy đủ: khởi động TOÀN BỘ ứng dụng (Tomcat thật, H2, dữ liệu mẫu) và gọi HTTP thật
 * bằng {@link RestTestClient} – client test mới của Spring Framework 7 (API fluent giống
 * {@code WebTestClient} nhưng không cần WebFlux).
 *
 * <p>{@code @AutoConfigureRestTestClient} (Boot 4) tạo bean {@code RestTestClient} trỏ sẵn tới server
 * đang chạy. Dùng cổng cố định (DEFINED_PORT = 28082) vì các HTTP client trong package {@code client}
 * gọi lại chính app qua {@code app.self-base-url} – giá trị này được tính lúc khởi động.
 *
 * <p>Mỗi test tự tạo dữ liệu riêng (SKU khác nhau) để không phụ thuộc thứ tự chạy.
 */
@SpringBootTest(webEnvironment = WebEnvironment.DEFINED_PORT, properties = "server.port=28082")
@AutoConfigureRestTestClient
class RestApiIntegrationTest {

    @Autowired
    private RestTestClient client;

    @Test
    void crudLifecycle() {
        // CREATE ⇒ 201 + Location + ETag
        var created = client.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sku", "LAP-0901", "name", "Laptop test", "category", "LAPTOP", "price", 500, "stock", 2))
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().exists(HttpHeaders.LOCATION)
                .expectHeader().valueEquals(HttpHeaders.ETAG, "\"0\"")
                .expectBody(Map.class).returnResult();
        String location = created.getResponseHeaders().getLocation().toString();
        assertThat(location).startsWith("http://localhost:28082/api/products/");

        // READ
        client.get().uri(location).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.sku").isEqualTo("LAP-0901");

        // duplicate SKU ⇒ 409
        client.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sku", "LAP-0901", "name", "Trùng", "category", "LAPTOP", "price", 1, "stock", 1))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.title").isEqualTo("Trùng SKU");

        // PATCH
        client.patch().uri(location)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("stock", 9))
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.stock").isEqualTo(9).jsonPath("$.version").isEqualTo(1);

        // DELETE ⇒ 204, rồi GET ⇒ 404 ProblemDetail
        client.delete().uri(location).exchange().expectStatus().isNoContent();
        client.get().uri(location).exchange()
                .expectStatus().isNotFound()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.requestId").exists();
    }

    @Test
    void validationErrorIsProblemDetailWithFieldErrors() {
        client.post().uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sku", "bad", "name", "", "price", 0))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.type").isEqualTo("https://api.example.com/problems/validation-error")
                .jsonPath("$.errors.length()").isEqualTo(6); // sku, name x2 (@NotBlank + @Size), category, price, stock
    }

    @Test
    void paginationSortingAndFiltering() {
        client.get().uri("/api/catalog/products?category=LAPTOP&sort=price,desc&size=3&page=0")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content.length()").isEqualTo(3)
                .jsonPath("$.content[0].sku").isEqualTo("LAP-0001") // đắt nhất 1999
                .jsonPath("$.page.size").isEqualTo(3)
                .jsonPath("$.page.totalElements").isEqualTo(8);

        client.get().uri("/api/catalog/products?sort=khongTonTai").exchange().expectStatus().isBadRequest();
        client.get().uri("/api/catalog/products?minPrice=10&maxPrice=1").exchange().expectStatus().isBadRequest();
        client.get().uri("/api/catalog/products/slice?size=4").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.hasNext").isEqualTo(true);
    }

    @Test
    void etagConditionalGetAndIfMatchUpdate() {
        String etag = client.get().uri("/api/cache/products/2").exchange()
                .expectStatus().isOk()
                .expectHeader().exists(HttpHeaders.LAST_MODIFIED)
                .expectHeader().valueMatches(HttpHeaders.CACHE_CONTROL, ".*max-age=60.*")
                .returnResult().getResponseHeaders().getETag();
        assertThat(etag).isNotNull();

        // If-None-Match khớp ⇒ 304 (cả kiểu ResponseEntity lẫn checkNotModified thủ công)
        client.get().uri("/api/cache/products/2").header(HttpHeaders.IF_NONE_MATCH, etag)
                .exchange().expectStatus().isNotModified();
        client.get().uri("/api/cache/products/2/manual").header(HttpHeaders.IF_NONE_MATCH, etag)
                .exchange().expectStatus().isNotModified();

        Map<String, Object> body = Map.of("name", "Dell XPS 13 (2026)", "category", "LAPTOP", "price", 1299, "stock", 7);
        // thiếu If-Match ⇒ 428
        client.put().uri("/api/cache/products/2").contentType(MediaType.APPLICATION_JSON).body(body)
                .exchange().expectStatus().isEqualTo(428);
        // If-Match đúng ⇒ 200 + ETag mới
        String newEtag = client.put().uri("/api/cache/products/2").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.IF_MATCH, etag).body(body)
                .exchange().expectStatus().isOk()
                .returnResult().getResponseHeaders().getETag();
        assertThat(newEtag).isNotEqualTo(etag);
        // If-Match cũ ⇒ 412
        client.put().uri("/api/cache/products/2").contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.IF_MATCH, etag).body(body)
                .exchange().expectStatus().isEqualTo(412);

        // ShallowEtagHeaderFilter
        String shallow = client.get().uri("/api/cache/shallow/products").exchange()
                .expectStatus().isOk().returnResult().getResponseHeaders().getETag();
        client.get().uri("/api/cache/shallow/products").header(HttpHeaders.IF_NONE_MATCH, shallow)
                .exchange().expectStatus().isNotModified();
    }

    @Test
    void apiVersioning() {
        client.get().uri("/api/versioning/products/1").exchange()
                .expectStatus().isOk()
                .expectHeader().exists("Deprecation")
                .expectBody().jsonPath("$.price").isEqualTo(1999.0).jsonPath("$.sku").doesNotExist();
        client.get().uri("/api/versioning/products/1").header("X-API-Version", "2.0").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.price.currency").isEqualTo("USD");
        client.get().uri("/api/versioning/products/1?api-version=2.0").exchange()
                .expectBody().jsonPath("$.price.currency").isEqualTo("USD");
        client.get().uri("/api/v2/products/1").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.price.amount").isEqualTo(1999.0);
        client.get().uri("/api/versioning/products/1").header("X-API-Version", "9.0").exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void hateoasLinks() {
        client.get().uri("/api/hateoas/products/1").exchange()
                .expectStatus().isOk()
                .expectHeader().contentTypeCompatibleWith(MediaType.parseMediaType("application/hal+json"))
                .expectBody()
                .jsonPath("$._links.self.href").isEqualTo("http://localhost:28082/api/hateoas/products/1")
                .jsonPath("$._links.order.href").exists();
        // LAP-0003 (id 3) hết hàng ⇒ không có link "order"
        client.get().uri("/api/hateoas/products/3").exchange()
                .expectBody().jsonPath("$._links.order").doesNotExist();
    }

    @Test
    void httpClientsCallThisApp() {
        client.get().uri("/api/client/rest-client/products/1").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.sku").isEqualTo("LAP-0001");
        client.get().uri("/api/client/rest-client/products/9999").exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.title").isEqualTo("Dịch vụ sản phẩm (remote) báo không tìm thấy");
        client.get().uri("/api/client/http-interface/round-trip").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.createdStatus").isEqualTo(201)
                .jsonPath("$.v2Representation.price.currency").isEqualTo("USD")
                .jsonPath("$.deleteStatus").isEqualTo(204);
        client.get().uri("/api/client/rest-template/products/2").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo(200);
    }

    @Test
    void crossCuttingConcerns() {
        client.get().uri("/api/crosscutting/me").header("X-User-Id", "an").header("X-User-Roles", "ADMIN")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().exists("X-Request-Id")
                .expectBody().jsonPath("$.isAdmin").isEqualTo(true);
        client.get().uri("/api/crosscutting/me").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/crosscutting/categories/sach/products").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$[0].category").isEqualTo("BOOK");
        client.get().uri("/api/crosscutting/orders?period=2026-01-01..2026-06-30").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.length()").isEqualTo(1);
        client.get().uri("/api/khong-ton-tai").exchange()
                .expectStatus().isNotFound()
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void corsPreflight() {
        client.options().uri("/api/products")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000");
        client.options().uri("/api/products")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void openApiDocsAreGenerated() {
        client.get().uri("/v3/api-docs").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.info.title").isEqualTo("Spring REST Demo – Product/Order Store");
    }
}
