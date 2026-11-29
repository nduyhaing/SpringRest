package com.example.rest.crosscutting;

import java.time.LocalDate;

/**
 * Khoảng ngày [from, to] – value object nhận từ query param dạng {@code 2026-01-01..2026-06-30}
 * nhờ {@link DateRangeFormatter}.
 */
public record DateRange(LocalDate from, LocalDate to) {

    public DateRange {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc");
        }
    }
}
