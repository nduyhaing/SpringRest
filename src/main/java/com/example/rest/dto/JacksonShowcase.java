package com.example.rest.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Record "trưng bày" các annotation Jackson thường gặp – trả về bởi {@code GET /api/dto/jackson}.
 *
 * <ul>
 *   <li>{@code @JsonProperty("product_name")} – đổi tên khi serialize/deserialize.</li>
 *   <li>{@code @JsonProperty(access = WRITE_ONLY)} – chỉ nhận vào (ví dụ mật khẩu), không bao giờ trả ra.</li>
 *   <li>{@code @JsonIgnore} – bỏ hẳn field khỏi JSON (cả vào lẫn ra).</li>
 *   <li>{@code @JsonInclude(NON_NULL)} – field {@code null} thì không xuất. Toàn cục:
 *       {@code spring.jackson.default-property-inclusion=non_null}.</li>
 *   <li>{@code @JsonFormat(pattern = "dd/MM/yyyy")} – định dạng ngày theo kiểu Việt Nam.</li>
 * </ul>
 */
@JsonInclude(JsonInclude.Include.NON_NULL) // áp dụng cho mọi field của record
public record JacksonShowcase(

        @JsonProperty("product_name") String name,

        @JsonFormat(pattern = "dd/MM/yyyy") LocalDate releaseDate,

        LocalDateTime lastSync, // không annotate ⇒ ISO-8601: "2026-11-28T10:15:30"

        BigDecimal price, // không annotate ⇒ số: 1299.00

        @JsonIgnore String internalCostPrice, // giá vốn nội bộ: KHÔNG bao giờ lộ ra API

        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String secretToken,

        String optionalNote, // null ⇒ bị ẩn nhờ @JsonInclude(NON_NULL)

        List<String> tags,

        Map<String, Object> attributes) {
}
