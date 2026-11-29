package com.example.rest.validation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Địa chỉ giao hàng (lồng trong {@link OrderRequest}); cũng dùng làm DTO đầu ra. */
public record AddressRequest(
        @NotBlank(message = "Đường/số nhà không được trống") @Size(max = 200) String street,
        @NotBlank(message = "Thành phố không được trống") String city,
        @Pattern(regexp = "\\d{5,6}", message = "Mã bưu chính phải gồm 5-6 chữ số") String zipCode) {
}
