package com.example.rest.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.ApiVersionInserter;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import org.springframework.web.service.registry.ImportHttpServices;

/**
 * Cấu hình 3 loại HTTP client – tất cả đều gọi lại chính ứng dụng này ({@code app.self-base-url}).
 *
 * <ul>
 *   <li><b>{@link RestClient}</b> (Spring 6.1+): API fluent, đồng bộ – <b>lựa chọn mặc định hiện nay</b>.
 *       Boot cung cấp sẵn bean {@code RestClient.Builder} đã gắn message converter (Jackson 3), ta chỉ
 *       thêm base URL.</li>
 *   <li><b>HTTP Interface</b> ({@link ProductClient}) đăng ký bằng {@code @ImportHttpServices} (Boot 4).
 *       Boot 3 phải tự viết {@code HttpServiceProxyFactory.builderFor(RestClientAdapter.create(rc))...createClient(...)}
 *       cho từng interface.</li>
 *   <li><b>{@link RestTemplate}</b>: API cũ (từ Spring 3), ở chế độ bảo trì – chỉ dùng cho code cũ.
 *       Boot 4: {@code RestTemplateBuilder} chuyển sang package {@code org.springframework.boot.restclient}.</li>
 * </ul>
 * (WebClient là client reactive của WebFlux – không cần trong ứng dụng MVC thuần.)
 */
@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = "self", types = ProductClient.class)
class HttpClientConfig {

    @Bean
    RestClient selfRestClient(RestClient.Builder builder, @Value("${app.self-base-url}") String baseUrl) {
        return builder.baseUrl(baseUrl)
                .defaultHeader("X-Client", "rest-client-demo") // header gửi kèm mọi request
                .build();
    }

    /** Cho các client trong group "self": gửi API version (từ {@code @GetExchange(version=...)}) bằng header. */
    @Bean
    RestClientHttpServiceGroupConfigurer selfGroupConfigurer() {
        return groups -> groups.filterByName("self")
                .forEachClient((group, builder) -> builder.apiVersionInserter(ApiVersionInserter.useHeader("X-API-Version")));
    }

    @Bean
    RestTemplate restTemplate(RestTemplateBuilder builder, @Value("${app.self-base-url}") String baseUrl) {
        return builder.rootUri(baseUrl).build();
    }
}
