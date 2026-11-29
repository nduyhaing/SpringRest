package com.example.rest.files;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import com.example.rest.files.FileStorageService.StoredFile;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * FEATURE 11: Upload / download file.
 *
 * <h2>Upload – multipart/form-data</h2>
 * Request được chia thành nhiều "part", mỗi part có tên, header riêng và nội dung (file hoặc text/JSON).
 * Spring (qua Servlet multipart của Tomcat) parse sẵn và đưa vào {@link MultipartFile}.
 * <ul>
 *   <li>{@code @RequestParam("file") MultipartFile} – 1 file.</li>
 *   <li>{@code @RequestParam("files") List<MultipartFile>} – nhiều file cùng tên part.</li>
 *   <li>{@code @RequestPart("meta") FileMeta} – part dạng JSON được Jackson đọc thành object
 *       (dựa trên Content-Type của PART đó).</li>
 * </ul>
 * Giới hạn kích thước: {@code spring.servlet.multipart.max-file-size}/{@code max-request-size}.
 * Vượt ⇒ {@code MaxUploadSizeExceededException} ⇒ <b>413 Content Too Large</b> (ProblemDetail).
 *
 * <h2>Download – Resource + Content-Disposition</h2>
 * Trả {@link Resource}: Spring stream nội dung file ra response (không nạp hết vào RAM), tự đặt
 * {@code Content-Length}, hỗ trợ cả {@code Range} (tải tiếp / tua video).
 * {@code Content-Disposition: attachment; filename="..."} ⇒ trình duyệt lưu file;
 * {@code inline} ⇒ hiển thị luôn (ảnh, PDF). Tên có dấu tiếng Việt được mã hoá theo RFC 5987
 * ({@code filename*=UTF-8''...}).
 */
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorageService storage;

    public FileController(FileStorageService storage) {
        this.storage = storage;
    }

    /** {@code curl -i -F "file=@README.md" localhost:18082/api/files} ⇒ 201 + Location */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StoredFile> upload(@RequestParam("file") MultipartFile file) {
        StoredFile stored = storage.store(file);
        return ResponseEntity.created(downloadUri(stored.name())).body(stored);
    }

    /** {@code curl -F "files=@pom.xml" -F "files=@README.md" localhost:18082/api/files/batch} */
    @PostMapping(path = "/batch", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public List<StoredFile> uploadMany(@RequestParam("files") List<MultipartFile> files) {
        return files.stream().map(storage::store).toList();
    }

    /**
     * File + metadata JSON trong cùng request:
     * <pre>
     * curl -F "file=@pom.xml" -F 'meta={"description":"File cấu hình","tags":["maven"]};type=application/json' \
     *      localhost:18082/api/files/with-metadata
     * </pre>
     */
    @PostMapping(path = "/with-metadata", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> uploadWithMeta(@RequestPart("file") MultipartFile file, @RequestPart("meta") FileMeta meta) {
        StoredFile stored = storage.store(file);
        return Map.of("file", stored, "meta", meta);
    }

    @GetMapping
    public List<StoredFile> list() {
        return storage.list();
    }

    /**
     * {@code curl -OJ localhost:18082/api/files/README.md} ({@code -J}: dùng tên từ Content-Disposition)
     * {@code curl -i "localhost:18082/api/files/README.md?inline=true"}
     */
    @GetMapping("/{filename}")
    public ResponseEntity<Resource> download(@PathVariable String filename,
                                             @RequestParam(defaultValue = "false") boolean inline) {
        Resource resource = storage.load(filename);
        // đoán Content-Type từ đuôi file; không đoán được ⇒ application/octet-stream ("dữ liệu nhị phân")
        MediaType type = MediaTypeFactory.getMediaType(resource).orElse(MediaType.APPLICATION_OCTET_STREAM);
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(filename, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(resource);
    }

    @DeleteMapping("/{filename}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String filename) {
        storage.delete(filename);
    }

    private static URI downloadUri(String filename) {
        return ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/files/{name}").buildAndExpand(filename).toUri();
    }

    /** Metadata gửi kèm file (part JSON). */
    public record FileMeta(String description, List<String> tags) {
    }
}
