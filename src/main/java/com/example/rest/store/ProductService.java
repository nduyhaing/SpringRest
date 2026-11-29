package com.example.rest.store;

import java.util.List;

import com.example.rest.dto.ProductMapper;
import com.example.rest.dto.ProductPatchRequest;
import com.example.rest.dto.ProductRequest;
import com.example.rest.error.DuplicateSkuException;
import com.example.rest.error.PreconditionFailedException;
import com.example.rest.error.ProductNotFoundException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tầng nghiệp vụ cho sản phẩm. Controller chỉ lo HTTP (đọc request, trả status/header),
 * còn logic + transaction nằm ở đây. Nhờ tách lớp, test {@code @WebMvcTest} chỉ cần mock class này.
 *
 * <p>Service <b>ném exception có nghĩa nghiệp vụ</b> ({@link ProductNotFoundException},
 * {@link DuplicateSkuException}...) thay vì trả {@code null} hay {@code ResponseEntity}. Việc đổi
 * exception thành HTTP status + ProblemDetail là việc của tầng web (package {@code error}).
 *
 * <p>{@code @Transactional(readOnly = true)} ở mức class: mặc định mọi method chỉ đọc (Hibernate
 * bỏ qua dirty-checking ⇒ nhanh hơn). Method ghi dữ liệu ghi đè bằng {@code @Transactional}.
 */
@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    /** Tất cả sản phẩm (lọc theo danh mục nếu có). Danh sách nhỏ nên không phân trang. */
    public List<Product> findAll(Category category) {
        return category == null
                ? repository.findAll(org.springframework.data.domain.Sort.by("id"))
                : repository.findByCategoryOrderByNameAsc(category);
    }

    public Product get(long id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    public Product getBySku(String sku) {
        return repository.findBySku(sku).orElseThrow(() -> ProductNotFoundException.bySku(sku));
    }

    /** Lọc động + phân trang + sắp xếp – package {@code paging}. */
    public Page<Product> search(Specification<Product> spec, Pageable pageable) {
        return repository.findAll(spec, pageable);
    }

    /** Phân trang kiểu Slice (không đếm tổng) – package {@code paging}. */
    public Slice<Product> slice(Pageable pageable) {
        return repository.readAllBy(pageable);
    }

    @Transactional
    public Product create(ProductRequest request) {
        if (repository.existsBySku(request.sku())) {
            throw new DuplicateSkuException(request.sku());
        }
        return repository.save(ProductMapper.toEntity(request));
    }

    /**
     * PUT – thay thế toàn bộ các field có thể sửa.
     *
     * @param expectedVersion phiên bản client đang giữ (lấy từ header {@code If-Match}); {@code null}
     *                        nghĩa là không kiểm tra. Khác phiên bản hiện tại ⇒ 412 Precondition Failed.
     */
    @Transactional
    public Product replace(long id, ProductRequest request, Long expectedVersion) {
        Product product = get(id);
        if (expectedVersion != null && !expectedVersion.equals(product.getVersion())) {
            throw new PreconditionFailedException(id, expectedVersion, product.getVersion());
        }
        product.setName(request.name());
        product.setDescription(request.description());
        product.setCategory(request.category());
        product.setPrice(request.price());
        product.setStock(request.stock());
        // saveAndFlush: ép Hibernate chạy UPDATE ngay ⇒ @Version tăng ⇒ response trả version/ETag mới
        return repository.saveAndFlush(product);
    }

    /** PATCH – chỉ đổi field khác null. */
    @Transactional
    public Product patch(long id, ProductPatchRequest patch) {
        Product product = get(id);
        if (patch.name() != null) {
            product.setName(patch.name());
        }
        if (patch.description() != null) {
            product.setDescription(patch.description());
        }
        if (patch.category() != null) {
            product.setCategory(patch.category());
        }
        if (patch.price() != null) {
            product.setPrice(patch.price());
        }
        if (patch.stock() != null) {
            product.setStock(patch.stock());
        }
        return repository.saveAndFlush(product);
    }

    /**
     * DELETE idempotent: xoá 1 lần hay 10 lần thì trạng thái server vẫn như nhau (sản phẩm không còn).
     * Vì vậy không ném lỗi nếu đã bị xoá trước đó – controller luôn trả 204.
     */
    @Transactional
    public void delete(long id) {
        repository.findById(id).ifPresent(repository::delete);
    }
}
