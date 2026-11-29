package com.example.rest.crosscutting;

import java.text.ParseException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;

import org.springframework.format.Formatter;

/**
 * FEATURE 10: <b>Formatter</b> – chuyển đổi HAI CHIỀU String ⇄ object, có tham số {@link Locale}.
 *
 * <p>Khác {@code Converter} (một chiều, không locale), {@code Formatter} có cả {@code parse}
 * (String ⇒ object, dùng khi bind request) và {@code print} (object ⇒ String, dùng khi tạo URL/hiển thị).
 * Hợp với kiểu "hiển thị cho người dùng": ngày, tiền tệ, khoảng giá trị.
 *
 * <p>Định dạng: {@code yyyy-MM-dd..yyyy-MM-dd}. Ví dụ:
 * {@code curl "localhost:18082/api/crosscutting/orders?period=2026-01-01..2026-12-31"}
 */
public class DateRangeFormatter implements Formatter<DateRange> {

    private static final String SEPARATOR = "..";

    @Override
    public DateRange parse(String text, Locale locale) throws ParseException {
        int idx = text.indexOf(SEPARATOR);
        if (idx < 0) {
            throw new ParseException("Khoảng ngày phải có dạng yyyy-MM-dd..yyyy-MM-dd", 0);
        }
        try {
            return new DateRange(LocalDate.parse(text.substring(0, idx).trim()),
                    LocalDate.parse(text.substring(idx + SEPARATOR.length()).trim()));
        } catch (DateTimeParseException e) {
            throw new ParseException("Ngày không hợp lệ: " + e.getParsedString(), e.getErrorIndex());
        }
    }

    @Override
    public String print(DateRange range, Locale locale) {
        return range.from() + SEPARATOR + range.to();
    }
}
