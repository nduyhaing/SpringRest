package com.example.rest.client;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * FEATURE 13: <b>HTTP Interface</b> – client HTTP khai báo (declarative), chỉ cần interface.
 *
 * <p>Giống Feign/Retrofit nhưng có sẵn trong Spring Framework 6+. Spring tạo proxy: mỗi lần gọi
 * method ⇒ dựng request từ annotation ({@code @GetExchange}, {@code @PathVariable}, {@code @RequestBody}...)
 * ⇒ gửi qua {@code RestClient} ⇒ đọc response thành kiểu trả về.
 *
 * <p>Boot 4: {@code @ImportHttpServices} (xem {@link HttpClientConfig}) đăng ký proxy thành bean,
 * base URL lấy từ {@code spring.http.serviceclient.<group>.base-url}. Ở đây client gọi CHÍNH app
 * này nên demo chạy offline.
 *
 * <p>Kiểu trả về: {@code T} (chỉ body), {@code ResponseEntity<T>} (có status + header),
 * {@code void}/{@code ResponseEntity<Void>}. Lỗi 4xx/5xx ⇒ ném {@code RestClientResponseException}.
 */
@HttpExchange("/api")
public interface ProductClient {

    @GetExchange("/products/{id}")
    RemoteProduct get(@PathVariable long id);

    @GetExchange("/products")
    List<RemoteProduct> list(@RequestParam(required = false) String category);

    /** Trả {@code ResponseEntity} để đọc header Location của 201 Created. */
    @PostExchange("/products")
    ResponseEntity<RemoteProduct> create(@RequestBody Map<String, Object> body);

    @DeleteExchange("/products/{id}")
    ResponseEntity<Void> delete(@PathVariable long id);

    /**
     * Framework 7: client cũng khai báo được API version. {@code ApiVersionInserter} (cấu hình trong
     * {@link HttpClientConfig}) quyết định version được gửi bằng header {@code X-API-Version}.
     */
    @GetExchange(url = "/versioning/products/{id}", version = "2.0")
    Map<String, Object> getV2(@PathVariable long id);
}
