package com.example.rest.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * 409 Conflict: SKU đã tồn tại. 409 dùng khi request hợp lệ về cú pháp nhưng xung đột với
 * <i>trạng thái hiện tại</i> của tài nguyên (trùng khoá, sai phiên bản, chuyển trạng thái không hợp lệ...).
 */
public class DuplicateSkuException extends ErrorResponseException {

    public DuplicateSkuException(String sku) {
        super(HttpStatus.CONFLICT, problem(sku), null);
    }

    private static ProblemDetail problem(String sku) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "SKU " + sku + " đã tồn tại");
        pd.setType(ProblemTypes.DUPLICATE_SKU);
        pd.setTitle("Trùng SKU");
        pd.setProperty("sku", sku);
        return pd;
    }
}
