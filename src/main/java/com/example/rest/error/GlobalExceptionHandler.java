package com.example.rest.error;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.example.rest.crosscutting.RequestIdFilter;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.util.StringUtils;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * FEATURE 4: Xử lý lỗi tập trung với {@code @RestControllerAdvice} + ProblemDetail (RFC 9457).
 *
 * <h2>ProblemDetail là gì?</h2>
 * Chuẩn RFC 9457 (thay RFC 7807) định nghĩa body lỗi thống nhất, content-type
 * {@code application/problem+json}:
 * <pre>
 * {
 *   "type": "https://api.example.com/problems/validation-error",  ← mã loại lỗi (URI)
 *   "title": "Dữ liệu không hợp lệ",                              ← tóm tắt ngắn, cố định theo type
 *   "status": 400,                                               ← lặp lại HTTP status
 *   "detail": "Có 2 lỗi ở dữ liệu gửi lên",                       ← giải thích cho lần lỗi này
 *   "instance": "/api/products",                                 ← URI nơi xảy ra lỗi
 *   "errors": [...], "timestamp": "...", "requestId": "..."      ← property mở rộng (tuỳ ý)
 * }
 * </pre>
 *
 * <h2>Cấu trúc class này</h2>
 * <ul>
 *   <li><b>{@code @RestControllerAdvice}</b> = {@code @ControllerAdvice} + {@code @ResponseBody}:
 *       các {@code @ExceptionHandler} bên trong áp dụng cho MỌI controller.</li>
 *   <li><b>Kế thừa {@link ResponseEntityExceptionHandler}</b>: lớp có sẵn của Spring, đã xử lý
 *       ~20 exception chuẩn của Spring MVC (thiếu param ⇒ 400, sai method ⇒ 405, sai media type
 *       ⇒ 415/406, route không tồn tại ⇒ 404, upload quá cỡ ⇒ 413, {@code ErrorResponseException},
 *       {@code ResponseStatusException}...) và đều trả ProblemDetail. Ta chỉ override chỗ cần đổi.</li>
 *   <li><b>{@code spring.mvc.problemdetails.enabled=true}</b>: Boot tự đăng ký một
 *       {@code ResponseEntityExceptionHandler} mặc định. Nhưng khi ứng dụng đã có bean kiểu này
 *       (chính là class này) thì bean của Boot <i>tự lùi</i> ({@code @ConditionalOnMissingBean}).
 *       Property vẫn để bật cho trường hợp xoá class này đi.</li>
 * </ul>
 *
 * <h2>Thứ tự ưu tiên</h2>
 * {@code @ExceptionHandler} cục bộ trong controller (xem {@code ClientDemoController}) &gt; advice
 * toàn cục. Trong một advice, Spring chọn handler có kiểu exception <i>gần nhất</i> trong cây kế thừa;
 * {@code Exception.class} là lưới an toàn cuối cùng.
 *
 * <p><b>Bảo mật:</b> không bao giờ trả stack trace / message nội bộ ra client cho lỗi 500 – chỉ log
 * phía server kèm {@code requestId} để tra cứu.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // =====================================================================================
    // 1) Override các handler có sẵn để đổi nội dung ProblemDetail
    // =====================================================================================

    /**
     * Lỗi validation của {@code @Valid @RequestBody} / {@code @Valid @ModelAttribute}.
     * Mặc định Spring chỉ trả {@code detail: "Invalid request content."}; ta bổ sung danh sách
     * lỗi theo từng field để client hiển thị cạnh ô nhập liệu.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, Object>> errors = new ArrayList<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.add(fieldError(fe.getField(), fe.getRejectedValue(), fe.getDefaultMessage()));
        }
        // lỗi cấp object (ví dụ @AssertTrue trên method của record, ràng buộc chéo nhiều field)
        ex.getBindingResult().getGlobalErrors().forEach(ge ->
                errors.add(fieldError(ge.getObjectName(), null, ge.getDefaultMessage())));

        ProblemDetail pd = validationProblem(errors);
        return handleExceptionInternal(ex, pd, headers, HttpStatus.BAD_REQUEST, request);
    }

    /**
     * Lỗi <b>method validation tích hợp sẵn của Spring MVC (6.1+)</b>: ràng buộc đặt trực tiếp
     * trên tham số {@code @PathVariable}, {@code @RequestParam}, {@code @RequestHeader}... (controller
     * KHÔNG có {@code @Validated} ở class). Xem {@code ValidationDemoController}.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, Object>> errors = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            String param = result.getMethodParameter().getParameterName();
            if (result instanceof ParameterErrors pe) {
                // tham số là object (ví dụ List<@Valid X> @RequestBody): có lỗi theo field
                for (FieldError fe : pe.getFieldErrors()) {
                    errors.add(fieldError(param + "." + fe.getField(), fe.getRejectedValue(), fe.getDefaultMessage()));
                }
            } else {
                for (MessageSourceResolvable error : result.getResolvableErrors()) {
                    errors.add(fieldError(param, result.getArgument(), error.getDefaultMessage()));
                }
            }
        }
        return handleExceptionInternal(ex, validationProblem(errors), headers, HttpStatus.BAD_REQUEST, request);
    }

    /** JSON sai cú pháp / sai kiểu (ví dụ {@code "price": "abc"}) – thông báo thân thiện hơn mặc định. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Không đọc được body của request: JSON/XML sai cú pháp hoặc sai kiểu dữ liệu");
        pd.setTitle("Body không hợp lệ");
        return handleExceptionInternal(ex, pd, headers, HttpStatus.BAD_REQUEST, request);
    }

    /**
     * Điểm "hội tụ": mọi response mà {@link ResponseEntityExceptionHandler} tạo ra đều đi qua đây
     * ⇒ chỗ lý tưởng để thêm property chung (timestamp, requestId) cho mọi ProblemDetail.
     */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail pd) {
            enrich(pd, request);
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    // =====================================================================================
    // 2) @ExceptionHandler cho exception riêng của ứng dụng / thư viện khác
    // =====================================================================================

    /** Exception nghiệp vụ thuần ⇒ 409 + property mở rộng. */
    @ExceptionHandler(OutOfStockException.class)
    public ResponseEntity<ProblemDetail> handleOutOfStock(OutOfStockException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        pd.setType(ProblemTypes.OUT_OF_STOCK);
        pd.setTitle("Không đủ hàng");
        pd.setProperty("sku", ex.getSku());
        pd.setProperty("requested", ex.getRequested());
        pd.setProperty("available", ex.getAvailable());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(enrich(pd, request));
    }

    /**
     * Lỗi <b>method validation qua AOP</b> ({@code @Validated} trên class service/controller):
     * Bean Validation ném {@link ConstraintViolationException} – không phải exception của Spring MVC
     * nên lớp cha không xử lý; mặc định sẽ thành 500. Ta map thành 400.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
        List<Map<String, Object>> errors = ex.getConstraintViolations().stream()
                .map(v -> fieldError(v.getPropertyPath().toString(), v.getInvalidValue(), v.getMessage()))
                .toList();
        return ResponseEntity.badRequest().body(enrich(validationProblem(errors), request));
    }

    /** {@code ?sort=khongTonTai} ⇒ Spring Data ném PropertyReferenceException; mặc định là 500, sửa thành 400. */
    @ExceptionHandler(PropertyReferenceException.class)
    public ResponseEntity<ProblemDetail> handleBadSortProperty(PropertyReferenceException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Không thể sắp xếp/lọc theo thuộc tính '" + ex.getPropertyName() + "'");
        pd.setTitle("Tham số sort không hợp lệ");
        return ResponseEntity.badRequest().body(enrich(pd, request));
    }

    /** Hai người cùng sửa một bản ghi (JPA {@code @Version} phát hiện) ⇒ 409. */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimisticLock(ObjectOptimisticLockingFailureException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Bản ghi vừa bị người khác cập nhật, hãy tải lại và thử lại");
        pd.setType(ProblemTypes.CONCURRENT_MODIFICATION);
        pd.setTitle("Xung đột cập nhật đồng thời");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(enrich(pd, request));
    }

    /**
     * Lưới an toàn cuối cùng: mọi exception không ai xử lý ⇒ 500 với thông báo chung chung.
     * Nếu exception có {@code @ResponseStatus} thì tôn trọng status đó (handler này chạy TRƯỚC
     * {@code ResponseStatusExceptionResolver} nên phải tự làm).
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, WebRequest request) {
        ResponseStatus rs = AnnotatedElementUtils.findMergedAnnotation(ex.getClass(), ResponseStatus.class);
        if (rs != null) {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(rs.code(),
                    StringUtils.hasText(rs.reason()) ? rs.reason() : ex.getMessage());
            return ResponseEntity.status(rs.code()).body(enrich(pd, request));
        }
        log.error("Lỗi không mong đợi", ex); // log đầy đủ stack trace phía server
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Đã xảy ra lỗi hệ thống. Vui lòng liên hệ hỗ trợ và cung cấp requestId.");
        pd.setType(ProblemTypes.INTERNAL);
        pd.setTitle("Lỗi hệ thống");
        return ResponseEntity.internalServerError().body(enrich(pd, request));
    }

    // =====================================================================================
    // helper
    // =====================================================================================

    private static ProblemDetail validationProblem(List<Map<String, Object>> errors) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Có " + errors.size() + " lỗi ở dữ liệu gửi lên");
        pd.setType(ProblemTypes.VALIDATION);
        pd.setTitle("Dữ liệu không hợp lệ");
        pd.setProperty("errors", errors);
        return pd;
    }

    private static Map<String, Object> fieldError(String field, Object rejected, String message) {
        Map<String, Object> m = new LinkedHashMap<>(); // LinkedHashMap giữ thứ tự key khi ra JSON
        m.put("field", field);
        m.put("rejectedValue", rejected == null ? null : String.valueOf(rejected));
        m.put("message", message);
        return m;
    }

    /** Thêm timestamp + requestId (do {@link RequestIdFilter} đặt vào request attribute). */
    private static ProblemDetail enrich(ProblemDetail pd, WebRequest request) {
        pd.setProperty("timestamp", Instant.now());
        Object requestId = request.getAttribute(RequestIdFilter.ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (requestId != null) {
            pd.setProperty("requestId", requestId);
        }
        return pd;
    }
}
