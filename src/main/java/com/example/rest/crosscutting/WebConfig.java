package com.example.rest.crosscutting;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Cấu hình Spring MVC bằng {@link WebMvcConfigurer} – "móc" vào cấu hình mặc định của Boot mà
 * KHÔNG tắt nó.
 *
 * <p><b>Đừng</b> đặt {@code @EnableWebMvc} ở đây: annotation đó bảo Spring "tôi tự cấu hình toàn bộ
 * MVC" ⇒ Boot tắt auto-config MVC (mất converter Jackson đã tuỳ biến, static resources, ...).
 *
 * <p>Các thành phần đăng ký bằng {@code new} (không phải bean) để class này không phụ thuộc bean
 * nào khác – nhờ vậy test {@code @WebMvcTest} (chỉ nạp tầng web) vẫn chạy được.
 */
@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {

    /** Interceptor chỉ áp dụng cho {@code /api/**}, bỏ qua Swagger/OpenAPI. */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new TimingInterceptor())
                .addPathPatterns("/api/**")
                .excludePathPatterns("/v3/api-docs/**", "/swagger-ui/**");
    }

    /** Resolver tự viết được hỏi SAU các resolver có sẵn của Spring. */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }

    /** {@code FormatterRegistry} nhận cả Converter lẫn Formatter. */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(new StringToCategoryConverter());
        registry.addFormatter(new DateRangeFormatter());
    }

    /**
     * Spring Framework 7: API mới {@code configureMessageConverters(HttpMessageConverters.ServerBuilder)}.
     * {@code configureMessageConvertersList} cho truy cập danh sách cuối cùng ⇒ thêm CSV vào CUỐI
     * (sau Jackson JSON/XML) để JSON vẫn là mặc định khi client không chỉ rõ Accept.
     * ({@code addCustomConverter} sẽ đặt converter lên ĐẦU danh sách.)
     */
    @Override
    public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
        builder.configureMessageConvertersList(converters -> converters.add(new CsvHttpMessageConverter()));
    }
}
