package com.example.rest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Điểm khởi động của ứng dụng demo REST API với Spring MVC (Spring Boot 4 / Spring Framework 7).
 *
 * <p><b>{@code @SpringBootApplication}</b> gộp 3 annotation:
 * <ul>
 *   <li>{@code @SpringBootConfiguration} – class này là một class cấu hình (@Configuration).</li>
 *   <li>{@code @EnableAutoConfiguration} – Boot tự cấu hình dựa trên thư viện có trên classpath:
 *       thấy {@code spring-webmvc} + Tomcat ⇒ dựng {@code DispatcherServlet}, Tomcat nhúng,
 *       các {@code HttpMessageConverter} (JSON Jackson 3, XML), validation, HATEOAS, JPA, ...</li>
 *   <li>{@code @ComponentScan} – quét package {@code com.example.rest} và các package con để tìm
 *       {@code @RestController}, {@code @Service}, {@code @Component}, {@code @Configuration}...</li>
 * </ul>
 *
 * <p><b>Lưu ý cho test:</b> KHÔNG đặt thêm annotation như {@code @EnableJpaAuditing} hay
 * {@code @EnableScheduling} lên class này. Các test "slice" như {@code @WebMvcTest} cũng nạp class
 * này, nên mọi cấu hình đặt ở đây sẽ bị kéo vào slice và có thể làm test lỗi.
 * Hãy đặt chúng ở một class {@code @Configuration} riêng.
 *
 * <p>Mỗi package con minh hoạ một nhóm tính năng; xem README.md để biết bảng tổng hợp.
 */
@SpringBootApplication
public class RestDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(RestDemoApplication.class, args);
    }
}
