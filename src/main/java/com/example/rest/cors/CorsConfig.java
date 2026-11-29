package com.example.rest.cors;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * FEATURE 9: CORS toàn cục.
 *
 * <h2>CORS là gì?</h2>
 * Trình duyệt áp dụng <i>Same-Origin Policy</i>: JavaScript ở {@code http://localhost:3000} (frontend)
 * không được đọc response từ {@code http://localhost:18082} (khác port = khác origin) trừ khi server
 * cho phép bằng các header {@code Access-Control-Allow-*}. CORS chỉ là luật của TRÌNH DUYỆT – curl,
 * Postman, server-to-server không bị ảnh hưởng.
 *
 * <h2>Preflight</h2>
 * Với request "không đơn giản" (PUT/DELETE, header tuỳ biến, Content-Type JSON...), trình duyệt gửi
 * trước một request {@code OPTIONS} kèm {@code Origin}, {@code Access-Control-Request-Method},
 * {@code Access-Control-Request-Headers}. Spring trả lời preflight tự động dựa trên cấu hình dưới đây.
 * <pre>
 * curl -i -X OPTIONS localhost:18082/api/products \
 *      -H "Origin: http://localhost:3000" -H "Access-Control-Request-Method: POST"   ⇒ 200 + Allow-Origin
 * curl -i -X OPTIONS localhost:18082/api/products \
 *      -H "Origin: http://evil.com" -H "Access-Control-Request-Method: POST"         ⇒ 403 Invalid CORS request
 * </pre>
 *
 * <p>Cấu hình toàn cục ở đây + {@code @CrossOrigin} trên controller ({@link CorsDemoController}) được
 * <b>gộp</b> lại. Nếu dùng Spring Security, phải bật {@code http.cors()} để Security dùng cùng cấu hình.
 */
@Configuration(proxyBeanMethods = false)
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:3000", "http://127.0.0.1:3000") // KHÔNG dùng "*" khi allowCredentials(true)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                // header mà JS phía client được phép ĐỌC từ response (mặc định chỉ vài header "an toàn")
                .exposedHeaders(HttpHeaders.LOCATION, HttpHeaders.ETAG, "X-Request-Id", "Deprecation", "Sunset")
                .allowCredentials(true) // cho phép gửi cookie / Authorization
                .maxAge(3600);          // trình duyệt cache kết quả preflight 1 giờ
    }
}
