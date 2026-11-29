package com.example.rest.crosscutting;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.util.Collection;

import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractHttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;

/**
 * FEATURE 10: <b>HttpMessageConverter tự viết</b> – xuất danh sách record ra CSV ({@code text/csv}).
 *
 * <h2>Vai trò của HttpMessageConverter</h2>
 * Là "phiên dịch viên" giữa object Java và bytes trên dây:
 * <ul>
 *   <li>Đọc: {@code @RequestBody} ⇒ chọn converter theo {@code Content-Type} của request.</li>
 *   <li>Ghi: giá trị trả về ⇒ chọn converter theo {@code Accept} (content negotiation) + kiểu trả về.</li>
 * </ul>
 * Có sẵn: String, byte[], Resource, Jackson JSON, Jackson XML, form... Ta thêm CSV.
 *
 * <h2>Cách dùng</h2>
 * Bất kỳ endpoint nào trả {@code Collection} đều tự hỗ trợ CSV khi client xin:
 * <pre>curl -H "Accept: text/csv" localhost:18082/api/products</pre>
 * Converter được thêm vào CUỐI danh sách ({@link WebConfig#configureMessageConverters}) để khi client
 * gửi {@code Accept: *}{@code /*} thì JSON vẫn được ưu tiên.
 *
 * <p>Chỉ hỗ trợ GHI (không đọc CSV vào). Với phần tử là record, header lấy theo tên các component.
 * Ghi kèm BOM UTF-8 để Excel hiển thị đúng tiếng Việt.
 */
public class CsvHttpMessageConverter extends AbstractHttpMessageConverter<Collection<?>> {

    public static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    public CsvHttpMessageConverter() {
        super(StandardCharsets.UTF_8, TEXT_CSV);
    }

    @Override
    protected boolean supports(Class<?> clazz) {
        return Collection.class.isAssignableFrom(clazz);
    }

    /** Không đọc CSV ⇒ request {@code Content-Type: text/csv} sẽ nhận 415. */
    @Override
    public boolean canRead(Class<?> clazz, MediaType mediaType) {
        return false;
    }

    @Override
    protected Collection<?> readInternal(Class<? extends Collection<?>> clazz, HttpInputMessage inputMessage) {
        throw new HttpMessageNotReadableException("Đọc CSV không được hỗ trợ", inputMessage);
    }

    @Override
    protected void writeInternal(Collection<?> items, HttpOutputMessage outputMessage) throws IOException {
        Writer writer = new OutputStreamWriter(outputMessage.getBody(), StandardCharsets.UTF_8);
        writer.write('﻿'); // BOM UTF-8
        boolean headerWritten = false;
        for (Object item : items) {
            if (item != null && item.getClass().isRecord()) {
                RecordComponent[] components = item.getClass().getRecordComponents();
                if (!headerWritten) {
                    writeRow(writer, components, null);
                    headerWritten = true;
                }
                writeRow(writer, components, item);
            } else {
                writer.write(escape(String.valueOf(item)));
                writer.write("\r\n"); // RFC 4180: xuống dòng CRLF
            }
        }
        writer.flush(); // không close – stream do Servlet container quản lý
    }

    private static void writeRow(Writer writer, RecordComponent[] components, Object item) throws IOException {
        for (int i = 0; i < components.length; i++) {
            if (i > 0) {
                writer.write(',');
            }
            if (item == null) {
                writer.write(components[i].getName()); // dòng header
            } else {
                try {
                    Object value = components[i].getAccessor().invoke(item);
                    writer.write(escape(value == null ? "" : String.valueOf(value)));
                } catch (ReflectiveOperationException e) {
                    throw new IOException("Không đọc được " + components[i].getName(), e);
                }
            }
        }
        writer.write("\r\n");
    }

    /** RFC 4180: giá trị chứa dấu phẩy, nháy kép hoặc xuống dòng thì bọc trong "..." và nhân đôi dấu ". */
    private static String escape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
