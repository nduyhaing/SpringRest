package com.example.rest.async;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import com.example.rest.dto.ProductMapper;
import com.example.rest.dto.ProductResponse;
import com.example.rest.store.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * FEATURE 12: Xử lý bất đồng bộ &amp; streaming trong Spring MVC (Servlet async).
 *
 * <h2>Vì sao cần?</h2>
 * Mặc định mỗi request chiếm 1 thread Tomcat suốt thời gian xử lý. Nếu phải chờ lâu (gọi service
 * chậm, chờ sự kiện, đẩy dữ liệu liên tục) thì thread bị "giam". Với Servlet async, controller trả về
 * một "lời hứa" (Callable / DeferredResult / CompletableFuture / Emitter); thread Tomcat được trả về
 * pool ngay; khi có kết quả, Spring "dispatch" lại để ghi response.
 *
 * <table border="1">
 *   <tr><th>Kiểu trả về</th><th>Ai tạo kết quả?</th><th>Dùng khi</th></tr>
 *   <tr><td>{@link Callable}</td><td>Spring chạy trên TaskExecutor của MVC</td><td>tác vụ chặn ngắn, muốn nhả thread Tomcat</td></tr>
 *   <tr><td>{@link DeferredResult}</td><td>BẤT KỲ thread nào gọi {@code setResult} (event, message queue...)</td><td>long polling, chờ sự kiện bên ngoài</td></tr>
 *   <tr><td>{@link CompletableFuture}</td><td>code của bạn (kết hợp nhiều tác vụ song song)</td><td>gọi song song nhiều nguồn rồi gộp</td></tr>
 *   <tr><td>{@link SseEmitter}</td><td>đẩy nhiều sự kiện {@code text/event-stream}</td><td>thông báo realtime một chiều server ⇒ trình duyệt</td></tr>
 *   <tr><td>{@link ResponseBodyEmitter}</td><td>đẩy nhiều object (mỗi object qua HttpMessageConverter)</td><td>NDJSON, stream danh sách lớn</td></tr>
 *   <tr><td>{@link StreamingResponseBody}</td><td>ghi thẳng vào {@code OutputStream}</td><td>file sinh động, báo cáo lớn</td></tr>
 * </table>
 *
 * <p>Timeout mặc định: {@code spring.mvc.async.request-timeout}. Hết giờ ⇒ {@code AsyncRequestTimeoutException}
 * ⇒ 503 (hoặc tự xử lý bằng {@code onTimeout}).
 *
 * <p><b>Java 21 + virtual threads</b> ({@code spring.threads.virtual.enabled=true}): Tomcat và
 * {@code applicationTaskExecutor} dùng virtual thread ⇒ code chặn kiểu đồng bộ cũng rẻ; async MVC
 * vẫn hữu ích cho streaming/SSE và chờ sự kiện.
 */
@RestController
@RequestMapping("/api/async")
public class AsyncController {

    private static final Logger log = LoggerFactory.getLogger(AsyncController.class);

    private final ProductService productService;
    private final Executor executor;
    private final ObjectWriter compactJson;

    /**
     * {@code applicationTaskExecutor}: executor mặc định do Boot tạo (cũng là executor của MVC async).
     * {@code JsonMapper}: Jackson 3 – bean do Boot cấu hình (bất biến; Jackson 2 là {@code ObjectMapper}).
     */
    public AsyncController(ProductService productService, @Qualifier("applicationTaskExecutor") Executor executor,
                           JsonMapper jsonMapper) {
        this.productService = productService;
        this.executor = executor;
        // NDJSON/SSE cần MỖI object trên MỘT dòng ⇒ tắt indent-output (đang bật toàn cục cho dễ đọc khi học)
        this.compactJson = jsonMapper.writer().without(SerializationFeature.INDENT_OUTPUT);
    }

    /** {@code curl localhost:18082/api/async/callable} – xem log: thread Tomcat khác thread xử lý. */
    @GetMapping("/callable")
    public Callable<Map<String, Object>> callable() {
        String requestThread = Thread.currentThread().toString();
        return () -> {
            sleep(500); // giả lập việc chậm
            return Map.of("requestThread", requestThread, "workerThread", Thread.currentThread().toString());
        };
    }

    /**
     * DeferredResult được hoàn thành bởi một thread khác sau 1 giây (giả lập "có sự kiện tới").
     * {@code ?timeoutMs=300} ⇒ hết giờ trước khi có kết quả ⇒ onTimeout trả 503 ProblemDetail.
     */
    @GetMapping("/deferred")
    public DeferredResult<ResponseEntity<?>> deferred(@RequestParam(defaultValue = "5000") long timeoutMs) {
        DeferredResult<ResponseEntity<?>> result = new DeferredResult<>(timeoutMs);
        result.onTimeout(() -> {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Chờ quá " + timeoutMs + " ms");
            pd.setTitle("Hết thời gian chờ");
            result.setErrorResult(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(pd));
        });
        CompletableFuture.runAsync(() -> {
            // setResult sau khi timeout đã xảy ra sẽ bị bỏ qua (trả về false)
            boolean accepted = result.setResult(ResponseEntity.ok(Map.of("event", "payment-confirmed", "at", Instant.now().toString())));
            log.info("DeferredResult setResult accepted = {}", accepted);
        }, CompletableFuture.delayedExecutor(1, TimeUnit.SECONDS, executor));
        return result;
    }

    /**
     * CompletableFuture: lấy 2 sản phẩm SONG SONG rồi gộp kết quả.
     * {@code curl "localhost:18082/api/async/compare?a=1&b=2"}
     */
    @GetMapping("/compare")
    public CompletableFuture<Map<String, Object>> compare(@RequestParam long a, @RequestParam long b) {
        CompletableFuture<ProductResponse> fa = CompletableFuture.supplyAsync(() -> ProductMapper.toResponse(productService.get(a)), executor);
        CompletableFuture<ProductResponse> fb = CompletableFuture.supplyAsync(() -> ProductMapper.toResponse(productService.get(b)), executor);
        // nếu 1 future lỗi (ProductNotFoundException) ⇒ Spring "mở" CompletionException và đưa exception gốc vào advice ⇒ 404
        return fa.thenCombine(fb, (pa, pb) -> Map.of(
                "a", pa, "b", pb,
                "cheaper", pa.price().compareTo(pb.price()) <= 0 ? pa.name() : pb.name()));
    }

    /**
     * Server-Sent Events: 5 sự kiện "giá thay đổi", mỗi giây một sự kiện.
     * {@code curl -N localhost:18082/api/async/sse} ({@code -N}: tắt buffer của curl để thấy từng sự kiện)
     * Trình duyệt: {@code new EventSource('/api/async/sse').addEventListener('price', e => ...)}.
     */
    @GetMapping(path = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sse(@RequestParam(defaultValue = "5") int count) {
        SseEmitter emitter = new SseEmitter(Duration.ofSeconds(30).toMillis());
        executor.execute(() -> {
            try {
                for (int i = 1; i <= count; i++) {
                    BigDecimal price = BigDecimal.valueOf(ThreadLocalRandom.current().nextInt(900, 1100));
                    emitter.send(SseEmitter.event()
                            .id(String.valueOf(i))              // client gửi lại Last-Event-ID khi kết nối lại
                            .name("price")                      // tên sự kiện (addEventListener('price'))
                            .data(compactJson.writeValueAsString(Map.of("sku", "LAP-0001", "price", price))) // JSON 1 dòng
                            .reconnectTime(3000));              // gợi ý thời gian tự kết nối lại (ms)
                    sleep(1000);
                }
                emitter.send(SseEmitter.event().name("done").data("hết"));
                emitter.complete();
            } catch (IOException e) {
                // client đóng kết nối giữa chừng (tắt tab) ⇒ dừng gửi
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    /**
     * ResponseBodyEmitter + NDJSON (mỗi dòng một JSON): client đọc và xử lý dần từng sản phẩm.
     * {@code curl -N localhost:18082/api/async/ndjson}
     */
    @GetMapping(path = "/ndjson", produces = MediaType.APPLICATION_NDJSON_VALUE)
    public ResponseBodyEmitter ndjson() {
        ResponseBodyEmitter emitter = new ResponseBodyEmitter();
        List<ProductResponse> products = productService.findAll(null).stream().limit(5).map(ProductMapper::toResponse).toList();
        executor.execute(() -> {
            try {
                for (ProductResponse p : products) {
                    // NDJSON: 1 object JSON gọn trên 1 dòng + "\n". (send(p, APPLICATION_JSON) cũng được, nhưng
                    // sẽ dùng converter toàn cục đang bật indent-output ⇒ JSON nhiều dòng, sai định dạng NDJSON)
                    emitter.send(compactJson.writeValueAsString(p) + "\n", MediaType.TEXT_PLAIN);
                    sleep(300);
                }
                emitter.complete();
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    /**
     * StreamingResponseBody: tự ghi bytes vào OutputStream (Spring chạy lambda trên TaskExecutor).
     * {@code curl -N localhost:18082/api/async/stream}
     */
    @GetMapping("/stream")
    public ResponseEntity<StreamingResponseBody> stream() {
        StreamingResponseBody body = (OutputStream out) -> {
            for (int i = 1; i <= 5; i++) {
                out.write(("Dòng báo cáo số " + i + " lúc " + Instant.now() + "\n").getBytes(StandardCharsets.UTF_8));
                out.flush(); // đẩy ngay xuống client, không đợi hết
                sleep(300);
            }
        };
        return ResponseEntity.ok().contentType(new MediaType("text", "plain", StandardCharsets.UTF_8)).body(body);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
