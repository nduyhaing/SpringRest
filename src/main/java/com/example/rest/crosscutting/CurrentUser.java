package com.example.rest.crosscutting;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Đánh dấu tham số controller cần được "tiêm" thông tin người dùng hiện tại ({@link UserInfo}).
 *
 * <pre>
 * &#64;GetMapping("/me")
 * public UserInfo me(&#64;CurrentUser UserInfo user) { ... }
 * </pre>
 * Giá trị do {@link CurrentUserArgumentResolver} tạo ra. Trong dự án thật thường lấy từ
 * Spring Security ({@code @AuthenticationPrincipal}); ở đây đọc header cho đơn giản.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUser {

    /** {@code true}: thiếu header ⇒ 401. {@code false}: thiếu header ⇒ khách (anonymous). */
    boolean required() default true;
}
