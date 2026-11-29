package com.example.rest.versioning;

import java.net.URI;
import java.time.ZonedDateTime;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.accept.ApiVersionDeprecationHandler;
import org.springframework.web.accept.ApiVersionResolver;
import org.springframework.web.accept.PathApiVersionResolver;
import org.springframework.web.accept.StandardApiVersionDeprecationHandler;

/**
 * Cấu hình API versioning bổ sung bằng bean (phần còn lại ở {@code spring.mvc.apiversion.*}).
 *
 * <p>Boot 4 ({@code WebMvcAutoConfiguration}) tự nhặt các bean kiểu {@link ApiVersionResolver},
 * {@code ApiVersionParser} và {@link ApiVersionDeprecationHandler} rồi đưa vào
 * {@code ApiVersionConfigurer} – không cần tự viết {@code WebMvcConfigurer#configureApiVersioning}.
 */
@Configuration(proxyBeanMethods = false)
class ApiVersionConfig {

    private static final Pattern VERSIONED_PATH = Pattern.compile("^/api/v\\d+/.*");

    /**
     * Đọc version từ đoạn path thứ 1 – CHỈ với URL dạng {@code /api/v2/...} (predicate). Không có
     * predicate thì resolver sẽ cố parse "products" trong {@code /api/products} thành version ⇒ lỗi 400
     * cho toàn bộ API khác!
     */
    @Bean
    ApiVersionResolver pathSegmentVersionResolver() {
        return new PathApiVersionResolver(1, path -> VERSIONED_PATH.matcher(path.value()).matches());
    }

    /**
     * Đánh dấu v1 là "deprecated" theo chuẩn: response v1 có thêm header
     * <ul>
     *   <li>{@code Deprecation} (RFC 9745) – từ khi nào bị deprecated,</li>
     *   <li>{@code Sunset} (RFC 8594) – ngày sẽ ngừng hẳn,</li>
     *   <li>{@code Link: <...>; rel="deprecation"} – trang hướng dẫn chuyển đổi.</li>
     * </ul>
     * Predicate giới hạn trong các URL có versioning – vì mọi request không gửi version đều được coi
     * là version mặc định 1.0, ta không muốn gắn header này lên toàn bộ API.
     */
    @Bean
    ApiVersionDeprecationHandler apiVersionDeprecationHandler() {
        StandardApiVersionDeprecationHandler handler = new StandardApiVersionDeprecationHandler();
        handler.configureVersion("1.0")
                .setRequestPredicate(req -> req.getRequestURI().startsWith("/api/versioning")
                        || VERSIONED_PATH.matcher(req.getRequestURI()).matches())
                .setDeprecationDate(ZonedDateTime.parse("2026-01-01T00:00:00Z"))
                .setSunsetDate(ZonedDateTime.parse("2027-06-30T00:00:00Z"))
                .setDeprecationLink(URI.create("https://api.example.com/docs/migrate-v1-to-v2"));
        return handler;
    }
}
