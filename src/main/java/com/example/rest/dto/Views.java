package com.example.rest.dto;

/**
 * Các "view" cho {@code @JsonView} – cho phép MỘT class DTO được serialize thành nhiều "hình dạng".
 *
 * <p>Gắn {@code @JsonView(Views.Summary.class)} lên field ⇒ field đó xuất hiện khi controller
 * trả về với view {@code Summary} (và mọi view con kế thừa nó, ví dụ {@code Detail}).
 * Kế thừa interface tạo quan hệ "Detail bao gồm Summary".
 *
 * <p><b>Jackson 3 lưu ý:</b> {@code MapperFeature.DEFAULT_VIEW_INCLUSION} mặc định là
 * {@code false} (Jackson 2 là {@code true}). Nghĩa là khi có view đang hoạt động, field KHÔNG gắn
 * {@code @JsonView} sẽ bị BỎ. Vì vậy hãy gắn view rõ ràng cho mọi field.
 *
 * <p><b>Khi nào dùng?</b> Khi các biểu diễn chỉ khác nhau vài field. Nếu khác nhau nhiều, tạo DTO
 * riêng sẽ dễ hiểu hơn (xem cách package {@code versioning} dùng {@code ProductV1}/{@code ProductV2}).
 */
public final class Views {

    private Views() {
    }

    /** Thông tin tóm tắt – dùng cho danh sách. */
    public interface Summary {
    }

    /** Thông tin đầy đủ – bao gồm luôn các field của Summary. */
    public interface Detail extends Summary {
    }
}
