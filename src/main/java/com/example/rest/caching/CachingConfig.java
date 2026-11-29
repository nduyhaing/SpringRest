package com.example.rest.caching;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/**
 * Đăng ký {@link ShallowEtagHeaderFilter} cho một nhóm URL.
 *
 * <p>Cách hoạt động: filter bọc response trong buffer, để controller ghi body xong rồi tính MD5 của
 * body làm ETag. Nếu trùng {@code If-None-Match} của request ⇒ bỏ body, trả 304.
 *
 * <p>{@link FilterRegistrationBean} cho phép chọn URL pattern, thứ tự, tên filter (thay vì áp
 * dụng cho mọi request như khi khai báo Filter là {@code @Component}). Không nên áp filter này cho
 * download file lớn / streaming vì nó phải giữ toàn bộ body trong bộ nhớ.
 */
@Configuration(proxyBeanMethods = false)
class CachingConfig {

    @Bean
    FilterRegistrationBean<ShallowEtagHeaderFilter> shallowEtagFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> reg = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        reg.addUrlPatterns("/api/cache/shallow/*"); // cú pháp URL pattern của Servlet (không phải Ant)
        reg.setName("shallowEtagHeaderFilter");
        return reg;
    }
}
