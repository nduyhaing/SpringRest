package com.example.rest.store;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** Repository đơn hàng. */
public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

    /** {@code WHERE created_at BETWEEN ? AND ? ORDER BY created_at} – dùng cho demo Formatter {@code DateRange}. */
    List<CustomerOrder> findByCreatedAtBetweenOrderByCreatedAtAsc(Instant from, Instant to);
}
