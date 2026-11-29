package com.example.rest.crosscutting;

import java.util.Arrays;
import java.util.List;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.server.ResponseStatusException;

/**
 * FEATURE 10: <b>HandlerMethodArgumentResolver</b> tự viết.
 *
 * <p>Mọi tham số của method controller ({@code @PathVariable}, {@code @RequestBody}, {@code Pageable}...)
 * đều được tạo bởi một ArgumentResolver. Spring hỏi lần lượt từng resolver "{@code supportsParameter}?";
 * resolver đầu tiên trả {@code true} sẽ được gọi {@code resolveArgument} để tạo giá trị.
 *
 * <p>Resolver này: tham số có {@link CurrentUser} và kiểu {@link UserInfo} ⇒ dựng UserInfo từ header
 * {@code X-User-Id} và {@code X-User-Roles} (danh sách cách nhau bởi dấu phẩy).
 *
 * <p>Lợi ích: controller không lặp lại code đọc header/token; dễ đổi nguồn (header ⇒ JWT) ở một chỗ;
 * dễ test. Đăng ký tại {@link WebConfig#addArgumentResolvers}.
 */
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    static final String USER_HEADER = "X-User-Id";
    static final String ROLES_HEADER = "X-User-Roles";

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class)
                && UserInfo.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String userId = webRequest.getHeader(USER_HEADER);
        if (!StringUtils.hasText(userId)) {
            CurrentUser annotation = parameter.getParameterAnnotation(CurrentUser.class);
            if (annotation != null && annotation.required()) {
                // 401: chưa xác thực (khác 403: đã xác thực nhưng không đủ quyền)
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Thiếu header " + USER_HEADER);
            }
            return UserInfo.ANONYMOUS;
        }
        String rolesHeader = webRequest.getHeader(ROLES_HEADER);
        List<String> roles = rolesHeader == null ? List.of()
                : Arrays.stream(rolesHeader.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        return new UserInfo(userId, roles);
    }
}
