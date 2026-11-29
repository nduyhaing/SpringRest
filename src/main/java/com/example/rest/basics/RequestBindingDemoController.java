package com.example.rest.basics;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.MatrixVariable;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * FEATURE 1 (tiếp): lấy dữ liệu từ mọi "ngóc ngách" của HTTP request.
 *
 * <p>Mỗi annotation trên tham số được xử lý bởi một {@code HandlerMethodArgumentResolver} có sẵn:
 * <ul>
 *   <li>{@code @PathVariable} – một đoạn của path: {@code /products/{id}}.</li>
 *   <li>{@code @RequestParam} – query string {@code ?a=1&b=2} (và field của form).</li>
 *   <li>{@code @RequestHeader} – header HTTP.</li>
 *   <li>{@code @CookieValue} – cookie.</li>
 *   <li>{@code @MatrixVariable} – cặp key=value nằm TRONG một đoạn path, ngăn cách bởi {@code ;}.</li>
 *   <li>{@code @ModelAttribute} – gom nhiều query param vào một object.</li>
 *   <li>{@code @RequestBody} – body (JSON/XML) – xem {@code ProductController}.</li>
 * </ul>
 * Kiểu dữ liệu được chuyển tự động (String ⇒ int, enum, LocalDate, List...) nhờ
 * {@code ConversionService}; chuyển lỗi ⇒ 400 {@code MethodArgumentTypeMismatchException}.
 */
@RestController
@RequestMapping("/api/basics")
public class RequestBindingDemoController {

    /**
     * {@code @RequestParam} các biến thể.
     * <pre>
     * curl "localhost:18082/api/basics/params?name=An&amp;tags=java&amp;tags=spring&amp;ids=1,2,3"
     * </pre>
     * <ul>
     *   <li>{@code name} – bắt buộc (mặc định {@code required = true}); thiếu ⇒ 400.</li>
     *   <li>{@code page} – có {@code defaultValue} ⇒ tự động thành không bắt buộc.</li>
     *   <li>{@code q} – {@code required = false} ⇒ {@code null} nếu thiếu.</li>
     *   <li>{@code sort} – {@code Optional} cũng có nghĩa là không bắt buộc.</li>
     *   <li>{@code tags} – {@code List}: lặp lại param ({@code tags=a&tags=b}).</li>
     *   <li>{@code ids} – {@code List<Long>}: cũng nhận dạng phân tách dấu phẩy ({@code ids=1,2,3}).</li>
     *   <li>{@code Map<String,String>} không tên – nhận TẤT CẢ query param (giá trị đầu tiên).</li>
     * </ul>
     */
    @GetMapping("/params")
    public Map<String, Object> params(@RequestParam String name,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(required = false) String q,
                                      @RequestParam Optional<String> sort,
                                      @RequestParam(required = false) List<String> tags,
                                      @RequestParam(required = false) List<Long> ids,
                                      @RequestParam Map<String, String> all) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", name);
        result.put("page", page);
        result.put("q", q);
        result.put("sort", sort.orElse("(không gửi)"));
        result.put("tags", tags);
        result.put("ids", ids);
        result.put("allParams", all);
        return result;
    }

    /**
     * {@code @PathVariable} với regex và nhiều biến.
     * {@code curl localhost:18082/api/basics/paths/2026/11/report-sales.pdf}
     */
    @GetMapping("/paths/{year:\\d{4}}/{month:\\d{1,2}}/{file:[a-z-]+}.{ext}")
    public Map<String, Object> paths(@PathVariable int year, @PathVariable int month,
                                     @PathVariable String file, @PathVariable String ext) {
        return Map.of("year", year, "month", month, "file", file, "ext", ext);
    }

    /**
     * {@code @RequestHeader}: một header cụ thể, header có giá trị mặc định, hoặc toàn bộ.
     * {@code curl -H "X-Client-Version: 2.3" -H "Accept-Language: en" localhost:18082/api/basics/headers}
     */
    @GetMapping("/headers")
    public Map<String, Object> headers(@RequestHeader(HttpHeaders.USER_AGENT) String userAgent,
                                       @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, defaultValue = "vi") String language,
                                       @RequestHeader(name = "X-Client-Version", required = false) String clientVersion,
                                       @RequestHeader HttpHeaders all) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userAgent", userAgent);
        result.put("language", language);
        result.put("clientVersion", clientVersion);
        result.put("headerNames", all.headerNames());
        return result;
    }

    /**
     * Đặt cookie bằng {@link ResponseCookie} (hỗ trợ HttpOnly, Secure, SameSite, Max-Age).
     * {@code curl -i -X POST "localhost:18082/api/basics/cookies?theme=dark"}
     */
    @PostMapping("/cookies")
    public ResponseEntity<Map<String, String>> setCookie(@RequestParam String theme) {
        ResponseCookie cookie = ResponseCookie.from("theme", theme)
                .httpOnly(true)       // JavaScript không đọc được ⇒ chống XSS đánh cắp cookie
                .sameSite("Lax")      // hạn chế gửi cookie từ site khác ⇒ giảm CSRF
                .path("/")
                .maxAge(Duration.ofDays(30))
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Map.of("saved", theme));
    }

    /**
     * Đọc cookie: {@code curl -b "theme=dark" localhost:18082/api/basics/cookies}.
     * Không có cookie ⇒ dùng {@code defaultValue}.
     */
    @GetMapping("/cookies")
    public Map<String, String> readCookie(@CookieValue(name = "theme", defaultValue = "light") String theme) {
        return Map.of("theme", theme);
    }

    /**
     * {@code @MatrixVariable}: tham số nằm trong một đoạn path, dạng {@code ;key=v1,v2}.
     * <pre>
     * curl "localhost:18082/api/basics/matrix/shirts;color=red,blue;size=M/reviews;stars=5"
     * </pre>
     * Với {@code PathPatternParser} (mặc định từ Boot 2.6), matrix variable được hỗ trợ sẵn.
     * {@code pathVar} chỉ ra đoạn path nào chứa biến (khi nhiều đoạn có biến trùng tên).
     * Ít dùng trong API hiện đại (query param phổ biến hơn), nhưng có trong đặc tả URI.
     */
    @GetMapping("/matrix/{product}/reviews")
    public Map<String, Object> matrix(@PathVariable String product,
                                      @MatrixVariable(name = "color", pathVar = "product", required = false) List<String> colors,
                                      @MatrixVariable(name = "size", pathVar = "product", defaultValue = "L") String size,
                                      @MatrixVariable Map<String, List<String>> allMatrixVars) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("product", product);
        result.put("colors", colors);
        result.put("size", size);
        result.put("allMatrixVars", allMatrixVars);
        return result;
    }

    /**
     * {@code @ModelAttribute} với record làm query object – xem {@link ProductQuery}.
     * {@code curl "localhost:18082/api/basics/search?q=mac&category=LAPTOP&minPrice=100&tags=new&tags=sale"}
     */
    @GetMapping("/search")
    public ProductQuery search(@ModelAttribute ProductQuery query) {
        return query; // trả lại để thấy Spring đã bind thế nào
    }

    /**
     * Chọn status code động bằng {@link ResponseEntity}. Ví dụ 202 Accepted: "đã nhận yêu cầu, sẽ xử lý
     * sau" – kèm Location tới tài nguyên theo dõi tiến độ (pattern cho tác vụ chạy lâu).
     * {@code curl -i -X POST localhost:18082/api/basics/reports}
     */
    @PostMapping("/reports")
    public ResponseEntity<Map<String, String>> startReport() {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header(HttpHeaders.LOCATION, "/api/basics/reports/job-123")
                .header(HttpHeaders.RETRY_AFTER, "5") // gợi ý client hỏi lại sau 5 giây
                .body(Map.of("jobId", "job-123", "status", "QUEUED"));
    }
}
