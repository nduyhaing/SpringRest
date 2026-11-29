package com.example.rest.store;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Repository Spring Data JPA – chỉ cần khai báo interface, Spring tự sinh code truy vấn.
 *
 * <ul>
 *   <li>{@link JpaRepository} cho sẵn CRUD + {@code findAll(Pageable)} trả về {@code Page}
 *       (có đếm tổng số bản ghi bằng một câu {@code SELECT COUNT}).</li>
 *   <li>{@link JpaSpecificationExecutor} cho phép lọc động bằng {@code Specification}
 *       (ghép điều kiện WHERE tuỳ theo query param nào được gửi) – xem {@link ProductSpecifications}.</li>
 * </ul>
 */
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /** Query sinh từ tên method: {@code WHERE sku = ?}. */
    Optional<Product> findBySku(String sku);

    boolean existsBySku(String sku);

    List<Product> findByCategoryOrderByNameAsc(Category category);

    /**
     * Trả về {@link Slice} thay vì {@code Page}: Slice KHÔNG chạy câu COUNT, chỉ lấy dư 1 bản ghi
     * để biết "còn trang sau không". Rẻ hơn với bảng lớn / infinite scroll.
     * ("readAllBy" = "lấy tất cả", phần "readAll" chỉ là tên mô tả.)
     */
    Slice<Product> readAllBy(Pageable pageable);
}
