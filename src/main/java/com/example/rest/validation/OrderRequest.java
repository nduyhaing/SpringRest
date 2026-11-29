package com.example.rest.validation;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * FEATURE 3: <b>nested validation</b> – validate object lồng nhau và từng phần tử của danh sách.
 *
 * <p>Bean Validation KHÔNG tự đi sâu vào object con. Phải gắn {@code @Valid} ("cascade"):
 * <ul>
 *   <li>{@code @Valid AddressRequest shippingAddress} ⇒ kiểm tra cả các ràng buộc bên trong địa chỉ.
 *       Lỗi có đường dẫn {@code shippingAddress.zipCode}.</li>
 *   <li>{@code List<@Valid OrderLineRequest> lines} ⇒ kiểm tra từng phần tử; lỗi có đường dẫn
 *       {@code lines[1].quantity}. ({@code @Valid} đặt trong generic = "container element constraint".)</li>
 * </ul>
 * Thiếu {@code @Valid} thì {@code @NotNull} trên chính field vẫn chạy, nhưng ràng buộc bên trong bị bỏ qua.
 *
 * <p><b>Ràng buộc chéo nhiều field</b>: method {@code isXxx()} gắn {@code @AssertTrue} – Bean
 * Validation coi đó là một "thuộc tính" ảo và kiểm tra nó (ở đây: không đặt trùng SKU trong 1 đơn).
 */
public record OrderRequest(

        @NotBlank(message = "Email là bắt buộc")
        @Email(message = "Email không hợp lệ")
        String customerEmail,

        @NotNull(message = "Địa chỉ giao hàng là bắt buộc")
        @Valid
        AddressRequest shippingAddress,

        @NotEmpty(message = "Đơn hàng phải có ít nhất 1 dòng")
        @Size(max = 10, message = "Tối đa {max} dòng mỗi đơn")
        List<@Valid @NotNull OrderLineRequest> lines,

        @Size(max = 200, message = "Ghi chú tối đa {max} ký tự")
        String note) {

    /**
     * Ràng buộc chéo: không lặp SKU. {@code @JsonIgnore} để Jackson không coi đây là property JSON.
     */
    @JsonIgnore
    @AssertTrue(message = "Mỗi SKU chỉ được xuất hiện một lần trong đơn")
    public boolean isSkusUnique() {
        if (lines == null) {
            return true; // trường hợp null đã do @NotEmpty báo lỗi
        }
        List<String> skus = lines.stream().filter(Objects::nonNull).map(OrderLineRequest::sku).toList();
        return skus.size() == skus.stream().distinct().count();
    }
}
