package com.example.rest.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.rest.store.Category;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.annotation.JsonView;

import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

/**
 * DTO đầu ra của sản phẩm – hình dạng JSON/XML mà client nhìn thấy.
 *
 * <p><b>Jackson 3:</b> lớp xử lý nằm ở package mới {@code tools.jackson.*}, nhưng các
 * <i>annotation</i> vẫn ở {@code com.fasterxml.jackson.annotation} (artifact
 * {@code jackson-annotations} dùng chung cho Jackson 2 và 3) – nên {@code @JsonProperty},
 * {@code @JsonFormat}, {@code @JsonView} vẫn import như cũ. Riêng annotation XML thì ở
 * {@code tools.jackson.dataformat.xml.annotation}.
 *
 * <ul>
 *   <li>{@code @JsonPropertyOrder}: cố định thứ tự field trong JSON (dễ đọc, ổn định cho test).</li>
 *   <li>{@code @JsonProperty("in_stock")}: đổi tên field khi serialize (Java dùng camelCase, JSON
 *       dùng snake_case). Toàn cục có thể dùng {@code spring.jackson.property-naming-strategy}.</li>
 *   <li>{@code @JsonFormat(shape = STRING)} trên {@code BigDecimal}: xuất giá dạng chuỗi
 *       {@code "1299.00"} để client JavaScript không mất độ chính xác số thực.</li>
 *   <li>{@code @JsonFormat(pattern, timezone)} trên {@code Instant}: định dạng thời gian. Mặc định
 *       Jackson 3 đã xuất ISO-8601 ({@code 2026-01-01T10:00:00Z}) – chỉ cần khi muốn khác.</li>
 *   <li>{@code @JsonView}: chọn field theo view – xem {@link Views}.</li>
 *   <li>{@code @JacksonXmlRootElement}: tên phần tử gốc khi trả XML ({@code <product>...}).</li>
 * </ul>
 */
@JsonPropertyOrder({"id", "sku", "name", "category", "price", "stock", "in_stock", "description", "createdAt", "updatedAt", "version"})
@JacksonXmlRootElement(localName = "product")
public record ProductResponse(

        @JsonView(Views.Summary.class) Long id,

        @JsonView(Views.Summary.class) String sku,

        @JsonView(Views.Summary.class) String name,

        @JsonView(Views.Detail.class) String description,

        @JsonView(Views.Summary.class) Category category,

        @JsonView(Views.Summary.class)
        @JsonFormat(shape = JsonFormat.Shape.STRING) // giá xuất dạng chuỗi "1299.00"
        BigDecimal price,

        @JsonView(Views.Detail.class) int stock,

        @JsonView(Views.Summary.class)
        @JsonProperty("in_stock") // đổi tên field trên JSON
        boolean inStock,

        @JsonView(Views.Detail.class)
        @JsonFormat(pattern = "dd/MM/yyyy HH:mm:ss", timezone = "Asia/Ho_Chi_Minh") // giờ Việt Nam
        Instant createdAt,

        @JsonView(Views.Detail.class) Instant updatedAt, // không annotate ⇒ ISO-8601 (mặc định Jackson 3)

        @JsonView(Views.Detail.class) Long version) {
}
