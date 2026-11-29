package com.example.rest.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FEATURE 14: Tài liệu API tự động với springdoc-openapi 3.x (dòng hỗ trợ Spring Boot 4).
 *
 * <p>springdoc quét các {@code @RestController} lúc chạy, đọc mapping, kiểu tham số/trả về, ràng buộc
 * Bean Validation ({@code @NotBlank}, {@code @Size}... ⇒ {@code required}, {@code maxLength}) và sinh
 * đặc tả OpenAPI 3:
 * <ul>
 *   <li>{@code http://localhost:18082/v3/api-docs} – JSON đặc tả (dùng để sinh client, import Postman).</li>
 *   <li>{@code http://localhost:18082/swagger-ui.html} – giao diện thử API trực tiếp trên trình duyệt.</li>
 * </ul>
 * Annotation {@code @Tag}, {@code @Operation}, {@code @ApiResponse} (package {@code io.swagger.v3.oas.annotations})
 * bổ sung mô tả – xem {@code ProductController}. Bean {@link OpenAPI} dưới đây khai báo thông tin chung.
 *
 * <p><b>Phiên bản:</b> springdoc 2.x ⇔ Boot 3; springdoc 3.x ⇔ Boot 4 (project dùng 3.2.0, được build
 * trên Boot 4.1.2).
 */
@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    @Bean
    OpenAPI storeOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Spring REST Demo – Product/Order Store")
                        .version("1.0")
                        .description("Demo các tính năng REST API với Spring MVC (Spring Boot 4)")
                        .contact(new Contact().name("DHN Learn"))
                        .license(new License().name("Apache 2.0")))
                .addServersItem(new Server().url("http://localhost:18082").description("Local"));
    }
}
