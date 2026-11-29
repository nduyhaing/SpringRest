package com.example.rest.crosscutting;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * FEATURE 10: <b>Servlet Filter</b> – gắn "request id" (correlation id) cho mỗi request.
 *
 * <h2>Filter vs HandlerInterceptor</h2>
 * <ul>
 *   <li><b>Filter</b> (chuẩn Servlet) chạy BÊN NGOÀI Spring MVC, trước cả {@code DispatcherServlet}:
 *       thấy mọi request (kể cả file tĩnh, /error, request bị Spring Security chặn), có thể bọc/thay
 *       request-response. Không biết controller nào sẽ xử lý.</li>
 *   <li><b>HandlerInterceptor</b> ({@link TimingInterceptor}) chạy BÊN TRONG Spring MVC, sau khi đã
 *       chọn được handler ⇒ biết method controller nào được gọi.</li>
 * </ul>
 *
 * <h2>Làm gì?</h2>
 * Lấy {@code X-Request-Id} từ client (hoặc API gateway) nếu có, không thì sinh UUID. Sau đó:
 * đưa vào <b>MDC</b> (mọi dòng log trong request tự có id – xem {@code logging.pattern.correlation}),
 * request attribute (để ProblemDetail chứa {@code requestId}), và header response (client báo lỗi
 * kèm id ⇒ dev tra log nhanh).
 *
 * <p>{@link OncePerRequestFilter}: đảm bảo chạy đúng 1 lần/request (kể cả khi có forward/error dispatch).
 * {@code @Component} ⇒ Boot tự đăng ký cho mọi URL; {@code @Order} cao nhất để chạy đầu tiên.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String ATTRIBUTE = "requestId";
    public static final String MDC_KEY = "requestId";

    /** Chỉ chấp nhận id "sạch" từ client – chống log injection (xuống dòng, ký tự lạ). */
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String requestId = (incoming != null && SAFE_ID.matcher(incoming).matches())
                ? incoming
                : UUID.randomUUID().toString().substring(0, 8);

        MDC.put(MDC_KEY, requestId);
        request.setAttribute(ATTRIBUTE, requestId);
        response.setHeader(HEADER, requestId); // đặt TRƯỚC khi chain chạy – sau đó response có thể đã commit
        try {
            chain.doFilter(request, response); // chuyển tiếp cho filter kế tiếp ⇒ ... ⇒ DispatcherServlet
        } finally {
            MDC.remove(MDC_KEY); // thread của Tomcat được tái sử dụng ⇒ phải dọn MDC
        }
    }
}
