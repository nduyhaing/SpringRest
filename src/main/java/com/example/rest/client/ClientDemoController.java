package com.example.rest.client;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

/**
 * FEATURE 13 (demo): gọi REST API bằng RestClient, HTTP Interface và RestTemplate.
 *
 * <pre>
 * curl localhost:18082/api/client/rest-client/products/1
 * curl -i localhost:18082/api/client/rest-client/products/9999   ⇒ 404 do onStatus + @ExceptionHandler cục bộ
 * curl localhost:18082/api/client/rest-client/exchange/9999
 * curl -X POST localhost:18082/api/client/rest-client/round-trip
 * curl localhost:18082/api/client/http-interface/products/1
 * curl localhost:18082/api/client/http-interface/round-trip
 * curl localhost:18082/api/client/rest-template/products/1
 * </pre>
 */
@RestController
@RequestMapping("/api/client")
public class ClientDemoController {

    private final RestClient restClient;
    private final ProductClient productClient;
    private final RestTemplate restTemplate;

    public ClientDemoController(RestClient selfRestClient, ProductClient productClient, RestTemplate restTemplate) {
        this.restClient = selfRestClient;
        this.productClient = productClient;
        this.restTemplate = restTemplate;
    }

    // ------------------------------------------------------------------ RestClient

    /**
     * {@code retrieve()} + {@code onStatus}: cách thông dụng nhất. Mặc định 4xx/5xx ném
     * {@code HttpClientErrorException}/{@code HttpServerErrorException}; {@code onStatus} cho phép đổi
     * thành exception nghiệp vụ của mình (ở đây: {@link RemoteProductNotFoundException}).
     */
    @GetMapping("/rest-client/products/{id}")
    public RemoteProduct restClientGet(@PathVariable long id) {
        return restClient.get()
                .uri("/api/products/{id}", id)          // biến URI được encode an toàn
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .onStatus(status -> status.value() == 404, (request, response) -> {
                    throw new RemoteProductNotFoundException(id);
                })
                .body(RemoteProduct.class);
    }

    /**
     * {@code exchange()}: tự xử lý toàn bộ response (status, header, body) – không ném exception tự động.
     * Hợp khi 404 là tình huống bình thường, hoặc cần đọc body lỗi (ProblemDetail) của server.
     */
    @GetMapping("/rest-client/exchange/{id}")
    public Map<String, Object> restClientExchange(@PathVariable long id) {
        return restClient.get()
                .uri("/api/products/{id}", id)
                .exchange((request, response) -> {
                    Map<String, Object> result = new LinkedHashMap<>();
                    HttpStatusCode status = response.getStatusCode();
                    result.put("status", status.value());
                    result.put("contentType", String.valueOf(response.getHeaders().getContentType()));
                    if (status.is2xxSuccessful()) {
                        result.put("product", response.bodyTo(RemoteProduct.class));
                    } else {
                        // server trả application/problem+json ⇒ đọc thành ProblemDetail
                        ProblemDetail problem = response.bodyTo(ProblemDetail.class);
                        result.put("problemTitle", problem == null ? null : problem.getTitle());
                        result.put("problemDetail", problem == null ? null : problem.getDetail());
                    }
                    return result;
                });
    }

    /**
     * POST ⇒ đọc 201 + Location bằng {@code toEntity()} ⇒ GET lại ⇒ DELETE (204) bằng {@code toBodilessEntity()}.
     */
    @PostMapping("/rest-client/round-trip")
    public Map<String, Object> restClientRoundTrip() {
        String sku = "ACC-" + (9000 + (int) (Math.random() * 999));
        ResponseEntity<RemoteProduct> created = restClient.post()
                .uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sku", sku, "name", "Chuột tạo bởi RestClient", "category", "ACCESSORY", "price", 19.9, "stock", 3))
                .retrieve()
                .toEntity(RemoteProduct.class);

        RemoteProduct body = created.getBody();
        List<RemoteProduct> accessories = restClient.get()
                .uri(uri -> uri.path("/api/products").queryParam("category", "ACCESSORY").build())
                .retrieve()
                .body(new ParameterizedTypeReference<List<RemoteProduct>>() { }); // generic ⇒ cần ParameterizedTypeReference

        ResponseEntity<Void> deleted = restClient.delete().uri("/api/products/{id}", body.id()).retrieve().toBodilessEntity();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("createdStatus", created.getStatusCode().value());
        result.put("location", String.valueOf(created.getHeaders().getLocation()));
        result.put("etag", created.getHeaders().getETag());
        result.put("created", body);
        result.put("accessoryCountWhileExisting", accessories == null ? 0 : accessories.size());
        result.put("deleteStatus", deleted.getStatusCode().value());
        return result;
    }

    // ------------------------------------------------------------------ HTTP Interface

    @GetMapping("/http-interface/products/{id}")
    public RemoteProduct httpInterfaceGet(@PathVariable long id) {
        return productClient.get(id); // 404 ⇒ HttpClientErrorException.NotFound ⇒ handler cục bộ bên dưới
    }

    /** Tạo ⇒ đọc v2 (có API version) ⇒ xoá, hoàn toàn qua interface. */
    @GetMapping("/http-interface/round-trip")
    public Map<String, Object> httpInterfaceRoundTrip() {
        String sku = "BOK-" + (9000 + (int) (Math.random() * 999));
        ResponseEntity<RemoteProduct> created = productClient.create(
                Map.of("sku", sku, "name", "Sách tạo bởi HTTP Interface", "category", "BOOK", "price", 9.5, "stock", 1));
        long id = created.getBody().id();
        Map<String, Object> v2 = productClient.getV2(id);
        ResponseEntity<Void> deleted = productClient.delete(id);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("createdStatus", created.getStatusCode().value());
        result.put("location", String.valueOf(created.getHeaders().getLocation()));
        result.put("v2Representation", v2);
        result.put("deleteStatus", deleted.getStatusCode().value());
        result.put("booksNow", productClient.list("BOOK").size());
        return result;
    }

    // ------------------------------------------------------------------ RestTemplate (legacy)

    /**
     * RestTemplate: {@code getForObject/getForEntity/postForEntity/exchange}. 4xx ⇒ ném
     * {@link HttpClientErrorException} (có subclass theo status, ví dụ {@code NotFound}).
     */
    @GetMapping("/rest-template/products/{id}")
    public Map<String, Object> restTemplateGet(@PathVariable long id) {
        ResponseEntity<RemoteProduct> response = restTemplate.getForEntity("/api/products/{id}", RemoteProduct.class, id);
        return Map.of("status", response.getStatusCode().value(), "product", response.getBody());
    }

    // ------------------------------------------------------------------ xử lý lỗi cục bộ

    /**
     * {@code @ExceptionHandler} trong controller: chỉ áp dụng cho controller này và được ưu tiên hơn
     * {@code @RestControllerAdvice} toàn cục.
     */
    @ExceptionHandler(RemoteProductNotFoundException.class)
    public ProblemDetail handleRemoteNotFound(RemoteProductNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Dịch vụ sản phẩm (remote) báo không tìm thấy");
        return pd;
    }

    /** Lỗi 4xx từ HTTP Interface / RestTemplate ⇒ chuyển tiếp status cho client của mình. */
    @ExceptionHandler(HttpClientErrorException.class)
    public ProblemDetail handleClientError(HttpClientErrorException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(ex.getStatusCode(), "Remote trả về " + ex.getStatusCode().value());
        pd.setTitle("Lỗi khi gọi dịch vụ remote");
        return pd;
    }

    /** Exception nghiệp vụ phía client. */
    public static class RemoteProductNotFoundException extends RuntimeException {
        RemoteProductNotFoundException(long id) {
            super("Remote không có sản phẩm " + id);
        }
    }
}
