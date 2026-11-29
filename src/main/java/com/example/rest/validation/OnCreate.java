package com.example.rest.validation;

import jakarta.validation.groups.Default;

/**
 * Nhóm validation (validation group) cho thao tác TẠO MỚI.
 *
 * <p>Group chỉ là một interface "đánh dấu". Ràng buộc nào ghi {@code groups = OnCreate.class} chỉ
 * được kiểm tra khi validate với nhóm này: {@code @Validated(OnCreate.class)}.
 *
 * <p><b>Vì sao {@code extends Default}?</b> Ràng buộc không ghi {@code groups} thuộc nhóm
 * {@code Default}. Nếu {@code OnCreate} không kế thừa {@code Default}, thì {@code @Validated(OnCreate.class)}
 * sẽ CHỈ kiểm tra các ràng buộc có ghi OnCreate và bỏ qua hết phần còn lại (lỗi hay gặp!).
 */
public interface OnCreate extends Default {
}
