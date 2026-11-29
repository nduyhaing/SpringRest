package com.example.rest.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * 412 Precondition Failed – client gửi {@code If-Match: "3"} nhưng tài nguyên đã ở phiên bản khác.
 *
 * <p>Đây là cơ chế <b>optimistic concurrency</b> ở tầng HTTP: client đọc tài nguyên (nhận ETag),
 * sửa, rồi gửi PUT kèm {@code If-Match: <ETag đã nhận>}. Nếu trong lúc đó người khác đã sửa
 * (ETag đổi) thì server từ chối với 412 thay vì ghi đè mất dữ liệu của người kia ("lost update").
 * Client phải GET lại bản mới, merge rồi thử lại.
 */
public class PreconditionFailedException extends ErrorResponseException {

    public PreconditionFailedException(long id, long expectedVersion, Long currentVersion) {
        super(HttpStatus.PRECONDITION_FAILED, problem(id, expectedVersion, currentVersion), null);
    }

    private static ProblemDetail problem(long id, long expected, Long current) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.PRECONDITION_FAILED,
                "Sản phẩm " + id + " đã bị thay đổi bởi người khác. Hãy tải lại rồi thử lại.");
        pd.setType(ProblemTypes.PRECONDITION_FAILED);
        pd.setTitle("Phiên bản không khớp");
        pd.setProperty("expectedVersion", expected);
        pd.setProperty("currentVersion", current);
        return pd;
    }
}
