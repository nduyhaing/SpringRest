package com.example.rest.files;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Lưu file upload vào thư mục trên đĩa (cấu hình {@code app.storage.upload-dir}).
 *
 * <p><b>Bảo mật khi nhận file:</b>
 * <ul>
 *   <li>KHÔNG tin tên file client gửi: có thể là {@code ../../etc/passwd} (path traversal). Ta chỉ
 *       lấy phần tên cuối, loại ký tự lạ, và kiểm tra đường dẫn cuối cùng vẫn nằm trong thư mục gốc.</li>
 *   <li>Giới hạn kích thước (ở {@code spring.servlet.multipart.*}) và nếu cần, kiểm tra loại file
 *       bằng nội dung (magic bytes) chứ không chỉ dựa vào đuôi / Content-Type do client khai.</li>
 * </ul>
 */
@Service
public class FileStorageService {

    private final Path root;

    public FileStorageService(@Value("${app.storage.upload-dir}") String uploadDir) throws IOException {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public StoredFile store(MultipartFile file) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File rỗng: " + file.getOriginalFilename());
        }
        String filename = safeName(file.getOriginalFilename());
        Path target = resolve(filename);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Không lưu được file " + filename, e);
        }
        return new StoredFile(filename, file.getSize(), file.getContentType());
    }

    public Resource load(String filename) {
        Path path = resolve(safeName(filename));
        if (!Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không có file " + filename);
        }
        return new PathResource(path);
    }

    public List<StoredFile> list() {
        try (Stream<Path> files = Files.list(root)) {
            return files.filter(Files::isRegularFile)
                    .map(p -> new StoredFile(p.getFileName().toString(), sizeOf(p), probe(p)))
                    .sorted((a, b) -> a.name().compareTo(b.name()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void delete(String filename) {
        try {
            Files.deleteIfExists(resolve(safeName(filename)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Chỉ giữ tên file (bỏ thư mục), thay ký tự không an toàn bằng "_". */
    private static String safeName(String original) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(original == null ? "" : original));
        if (!StringUtils.hasText(name) || name.contains("..")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tên file không hợp lệ: " + original);
        }
        return name.replaceAll("[^\\p{L}\\p{N}._-]", "_"); // \p{L}: mọi chữ cái (kể cả tiếng Việt)
    }

    private Path resolve(String filename) {
        Path path = root.resolve(filename).normalize();
        if (!path.startsWith(root)) { // chốt chặn cuối chống path traversal
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đường dẫn không hợp lệ");
        }
        return path;
    }

    private static long sizeOf(Path p) {
        try {
            return Files.size(p);
        } catch (IOException e) {
            return -1;
        }
    }

    private static String probe(Path p) {
        try {
            return Files.probeContentType(p);
        } catch (IOException e) {
            return null;
        }
    }

    /** Thông tin file đã lưu. */
    public record StoredFile(String name, long size, String contentType) {
    }
}
