package com.example.rest.crosscutting;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

/**
 * FEATURE 10: <b>HandlerInterceptor</b> – đo thời gian xử lý và log mỗi request.
 *
 * <p>Vòng đời (đăng ký trong {@link WebConfig#addInterceptors}):
 * <ol>
 *   <li>{@code preHandle} – TRƯỚC khi gọi controller. Trả {@code false} ⇒ dừng luôn (ví dụ: chặn khi
 *       thiếu API key, rate limit). Ở đây: ghi lại thời điểm bắt đầu.</li>
 *   <li>{@code postHandle} – SAU controller, trước khi render view. Với {@code @ResponseBody} thì body
 *       đã được ghi ⇒ KHÔNG thêm header được nữa ở bước này (lỗi hay gặp).</li>
 *   <li>{@code afterCompletion} – sau khi xong hẳn (kể cả khi có exception) ⇒ chỗ để log/dọn dẹp.</li>
 * </ol>
 *
 * <p>Implement {@link AsyncHandlerInterceptor} để nhận thêm {@code afterConcurrentHandlingStarted}:
 * với controller bất đồng bộ (Callable, DeferredResult...), thread Tomcat được trả về ngay, còn
 * {@code postHandle/afterCompletion} chỉ chạy ở lần "dispatch" thứ hai khi kết quả có.
 */
public class TimingInterceptor implements AsyncHandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(TimingInterceptor.class);
    private static final String START = TimingInterceptor.class.getName() + ".start";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (request.getAttribute(START) == null) { // async: preHandle chạy lại ở dispatch thứ 2 – giữ mốc ban đầu
            request.setAttribute(START, System.nanoTime());
        }
        return true; // tiếp tục xử lý
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView mav) {
        // không dùng trong REST – để đây cho đủ vòng đời
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        log.debug("Bắt đầu xử lý bất đồng bộ: {} – thread Tomcat được giải phóng", request.getRequestURI());
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Object start = request.getAttribute(START);
        long ms = start == null ? -1 : (System.nanoTime() - (long) start) / 1_000_000;
        // handler là HandlerMethod khi request đi vào @RequestMapping (có thể là ResourceHttpRequestHandler với file tĩnh)
        String target = handler instanceof HandlerMethod hm
                ? hm.getBeanType().getSimpleName() + "#" + hm.getMethod().getName()
                : handler.getClass().getSimpleName();
        log.info("{} {} -> {} [{}] {} ms", request.getMethod(), request.getRequestURI(), response.getStatus(), target, ms);
    }
}
