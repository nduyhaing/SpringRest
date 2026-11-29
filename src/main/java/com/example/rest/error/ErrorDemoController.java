package com.example.rest.error;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * FEATURE 4 (demo): các cách phát sinh lỗi và response tương ứng. Mọi endpoint đều trả
 * {@code application/problem+json}.
 *
 * <pre>
 * curl -i localhost:18082/api/errors/response-status        ⇒ 403 (ResponseStatusException)
 * curl -i localhost:18082/api/errors/error-response         ⇒ 402 (ErrorResponseException + property)
 * curl -i localhost:18082/api/errors/out-of-stock           ⇒ 409 (exception thuần + @ExceptionHandler)
 * curl -i localhost:18082/api/errors/gone                   ⇒ 410 (@ResponseStatus trên exception)
 * curl -i localhost:18082/api/errors/unexpected             ⇒ 500 (lưới an toàn, không lộ chi tiết)
 * curl -i localhost:18082/api/errors/missing-param          ⇒ 400 (thiếu @RequestParam bắt buộc)
 * curl -i -X DELETE localhost:18082/api/errors/unexpected   ⇒ 405 Method Not Allowed + header Allow
 * curl -i localhost:18082/api/khong-ton-tai                 ⇒ 404 (NoResourceFoundException)
 * </pre>
 */
@RestController
@RequestMapping("/api/errors")
public class ErrorDemoController {

    /**
     * {@link ResponseStatusException}: cách nhanh nhất để "ném" một status kèm lý do, không cần tạo
     * class exception riêng. Thích hợp cho lỗi đơn lẻ trong controller.
     */
    @GetMapping("/response-status")
    public String responseStatus() {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem báo cáo doanh thu");
    }

    /**
     * {@link ErrorResponseException} tạo tại chỗ với ProblemDetail đầy đủ: type, title, instance và
     * property tuỳ biến ({@code balance}, {@code required}).
     */
    @GetMapping("/error-response")
    public String errorResponse() {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.PAYMENT_REQUIRED,
                "Số dư ví không đủ để thanh toán đơn hàng");
        pd.setType(URI.create("https://api.example.com/problems/insufficient-balance"));
        pd.setTitle("Số dư không đủ");
        pd.setInstance(URI.create("/api/wallets/42"));
        pd.setProperty("balance", 30_000);
        pd.setProperty("required", 125_000);
        throw new ErrorResponseException(HttpStatus.PAYMENT_REQUIRED, pd, null);
    }

    @GetMapping("/out-of-stock")
    public String outOfStock() {
        throw new OutOfStockException("LAP-0001", 10, 3);
    }

    @GetMapping("/gone")
    public String gone() {
        throw new LegacyFeatureGoneException();
    }

    @GetMapping("/unexpected")
    public String unexpected() {
        throw new IllegalStateException("NullPointer ở dòng 42 của DAO nội bộ – không được lộ ra client!");
    }

    /** Thiếu param bắt buộc ⇒ {@code MissingServletRequestParameterException} ⇒ 400 (lớp cha xử lý). */
    @GetMapping("/missing-param")
    public String missingParam(@RequestParam String required) {
        return "ok: " + required;
    }
}
