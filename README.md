# Spring REST – Xây dựng REST API với Spring MVC (Spring Boot 4)

Project học tập, chạy được ngay, minh hoạ **đầy đủ các tính năng chính** khi xây dựng REST API bằng
Spring MVC trên **Spring Boot 4.1.2** (Spring Framework 7, Jackson 3, Java 21). Domain là một cửa hàng
nhỏ gồm **Sản phẩm (Product)** và **Đơn hàng (Order)**, lưu bằng Spring Data JPA + H2 in-memory.

Mỗi nhóm tính năng nằm trong một package riêng. Mỗi class có Javadoc tiếng Việt giải thích *là gì,
khi nào dùng, hoạt động thế nào*. File `requests.http` chứa sẵn mọi request để bấm chạy trong IntelliJ.

> **Cổng:** app chạy ở **18082** (cổng 8082 trên máy này đã bị Rancher Desktop chiếm).
> Test tích hợp dùng cổng 28082 nên chạy được cả khi app đang mở.

---

## Mục lục

1. [REST là gì – nhắc nhanh](#1-rest-là-gì--nhắc-nhanh)
2. [Vòng đời một request trong Spring MVC](#2-vòng-đời-một-request-trong-spring-mvc)
3. [Chạy project](#3-chạy-project)
4. [Bảng tính năng](#4-bảng-tính-năng)
5. [Chi tiết từng tính năng](#5-chi-tiết-từng-tính-năng) (1–14)
6. [Test](#6-test)
7. [Best practices tổng hợp](#7-best-practices-tổng-hợp)
8. [Cấu trúc thư mục](#8-cấu-trúc-thư-mục)

---

## 1. REST là gì – nhắc nhanh

REST (REpresentational State Transfer) là phong cách thiết kế API dựa trên HTTP:

| Nguyên tắc | Ý nghĩa thực tế |
|---|---|
| **Tài nguyên (resource)** có URI | `/api/products/1`, `/api/orders` – danh từ số nhiều, không phải động từ (`/getProduct` ✘) |
| **HTTP method** thể hiện hành động | GET đọc, POST tạo, PUT thay thế, PATCH sửa một phần, DELETE xoá |
| **Biểu diễn (representation)** | Cùng tài nguyên có thể trả JSON, XML, CSV… (content negotiation) |
| **Stateless** | Mỗi request tự mang đủ thông tin (token, version…); server không nhớ "phiên" |
| **Status code** có nghĩa | 2xx thành công, 4xx lỗi phía client, 5xx lỗi phía server |
| **Cacheable** | ETag, Cache-Control, Last-Modified |
| **HATEOAS** | Response chứa link tới hành động tiếp theo |

Mô hình trưởng thành Richardson: mức 0 (một URL, POST hết) → mức 1 (nhiều tài nguyên) → mức 2 (dùng
đúng HTTP method + status) → mức 3 (HATEOAS). Hầu hết API thực tế ở mức 2; package `hateoas` minh hoạ mức 3.

---

## 2. Vòng đời một request trong Spring MVC

```
Client ──HTTP──► Tomcat
                  │
                  ▼
        ┌──────────────────────┐   Servlet Filter (RequestIdFilter, ShallowEtagHeaderFilter, CORS…)
        │   Filter chain       │   chạy TRƯỚC Spring MVC, thấy mọi request
        └─────────┬────────────┘
                  ▼
        ┌──────────────────────┐
        │  DispatcherServlet   │   "Front controller" duy nhất của Spring MVC
        └─────────┬────────────┘
                  │ 1. HandlerMapping: URL + method + headers + consumes/produces + API version
                  │    ⇒ tìm @RequestMapping phù hợp (không có ⇒ 404 NoResourceFoundException)
                  ▼
        ┌──────────────────────┐
        │ HandlerInterceptor   │   2. preHandle (TimingInterceptor ghi thời điểm bắt đầu)
        └─────────┬────────────┘
                  ▼
        ┌──────────────────────┐   3. HandlerMethodArgumentResolver tạo từng tham số:
        │ Argument resolvers   │      @PathVariable, @RequestParam, @RequestBody (qua HttpMessageConverter),
        │ + Validation         │      Pageable, @CurrentUser (tự viết)… rồi chạy Bean Validation
        └─────────┬────────────┘
                  ▼
        ┌──────────────────────┐
        │   @RestController    │   4. Gọi method của bạn ⇒ trả object / ResponseEntity / Callable…
        └─────────┬────────────┘
                  ▼
        ┌──────────────────────┐   5. ReturnValueHandler + HttpMessageConverter:
        │ Message converters   │      chọn định dạng theo Accept (content negotiation) ⇒ ghi body
        └─────────┬────────────┘      (Jackson JSON / Jackson XML / CSV tự viết…)
                  ▼
        postHandle / afterCompletion của interceptor (log thời gian)

  Nếu có exception ở bất kỳ bước 1–5:
        HandlerExceptionResolver ⇒ @ExceptionHandler trong controller ⇒ @RestControllerAdvice
        (GlobalExceptionHandler) ⇒ ProblemDetail (application/problem+json)
```

Điểm "móc" để tuỳ biến, và nơi chúng nằm trong project:

| Điểm mở rộng | Dùng để | Trong project |
|---|---|---|
| `Filter` | request id, logging thô, nén, bảo mật | `crosscutting/RequestIdFilter`, `caching/CachingConfig` |
| `HandlerInterceptor` | đo thời gian, kiểm tra API key, cần biết controller nào | `crosscutting/TimingInterceptor` |
| `HandlerMethodArgumentResolver` | tham số tuỳ biến cho controller | `crosscutting/CurrentUserArgumentResolver` |
| `Converter` / `Formatter` | chuyển String ⇄ kiểu Java cho path/query | `crosscutting/StringToCategoryConverter`, `DateRangeFormatter` |
| `HttpMessageConverter` | định dạng body mới | `crosscutting/CsvHttpMessageConverter` |
| `@RestControllerAdvice` | xử lý lỗi tập trung | `error/GlobalExceptionHandler` |
| `WebMvcConfigurer` | đăng ký tất cả những thứ trên | `crosscutting/WebConfig`, `cors/CorsConfig` |

---

## 3. Chạy project

Yêu cầu: Java 21, Maven 3.9. File `.mvn/maven.config` trỏ tới `.mvn/settings-central.xml` để tải thư viện
thẳng từ Maven Central (không cần VPN/Artifactory nội bộ).

```bash
cd C:/DHNlearn/SpringRest
mvn spring-boot:run          # chạy app ở http://localhost:18082
mvn test                     # chạy 26 test (slice + tích hợp)
```

IntelliJ: mở thư mục, dùng các run config trong `.run/`:

| Run config | Làm gì |
|---|---|
| `REST - App (port 18082)` | chạy `RestDemoApplication` |
| `REST - All tests` | chạy mọi test trong `com.example.rest` |
| `REST - ProductController slice test (WebMvcTest)` | test lát cắt tầng web |
| `REST - Integration test (RestTestClient)` | test tích hợp với server thật |

Sau khi chạy app:

* `requests.http` – mở trong IntelliJ, bấm ▶ từng request.
* Swagger UI: <http://localhost:18082/swagger-ui.html>
* OpenAPI JSON: <http://localhost:18082/v3/api-docs>

Dữ liệu mẫu (`store/DataInitializer`): 30 sản phẩm (id 1–30, SKU `LAP-0001`…`ACC-0007`, vài sản phẩm
`stock = 0`, ví dụ id 3 `LAP-0003`) và 2 đơn hàng (tháng 3 và tháng 10/2026). H2 in-memory nên mỗi lần
khởi động lại dữ liệu trở về ban đầu.

---

## 4. Bảng tính năng

| # | Tính năng | Package / file | Thử nhanh |
|---|---|---|---|
| 1 | CRUD, mapping, binding, status code, Location, HEAD/OPTIONS | `basics/ProductController`, `basics/RequestBindingDemoController` | `curl -i -X POST localhost:18082/api/products -H "Content-Type: application/json" -d '{"sku":"LAP-0500","name":"Laptop","category":"LAPTOP","price":799,"stock":4}'` |
| 2 | DTO record, Jackson 3, `@JsonView`, JSON ⇄ XML, produces/consumes | `dto/*` | `curl -H "Accept: application/xml" localhost:18082/api/dto/products/1` |
| 3 | Validation: `@Valid`, groups, nested, custom constraint, method validation | `validation/*`, `dto/ProductRequest` | `curl "localhost:18082/api/validation/items/0?limit=500"` |
| 4 | Xử lý lỗi, ProblemDetail RFC 9457 | `error/*` | `curl -i localhost:18082/api/errors/error-response` |
| 5 | Phân trang, sắp xếp, lọc, PagedModel, Slice | `paging/*` | `curl "localhost:18082/api/catalog/products?category=LAPTOP&sort=price,desc&size=3"` |
| 6 | HATEOAS (HAL) | `hateoas/*` | `curl localhost:18082/api/hateoas/products/1` |
| 7 | API versioning (Boot 4) | `versioning/*` | `curl -H "X-API-Version: 2.0" localhost:18082/api/versioning/products/1` |
| 8 | ETag, 304, Cache-Control, Last-Modified, If-Match ⇒ 412 | `caching/*` | `curl -i -H 'If-None-Match: "0"' localhost:18082/api/cache/products/1` |
| 9 | CORS | `cors/*` | `curl -i -X OPTIONS localhost:18082/api/products -H "Origin: http://localhost:3000" -H "Access-Control-Request-Method: POST"` |
| 10 | Filter, Interceptor, ArgumentResolver, MessageConverter, Converter/Formatter | `crosscutting/*` | `curl -H "Accept: text/csv" localhost:18082/api/products` |
| 11 | Upload / download file | `files/*` | `curl -i -F "file=@pom.xml" localhost:18082/api/files` |
| 12 | Async: Callable, DeferredResult, CompletableFuture, SSE, Streaming, Emitter | `async/AsyncController` | `curl -N localhost:18082/api/async/sse` |
| 13 | RestClient, HTTP Interface (`@ImportHttpServices`), RestTemplate | `client/*` | `curl localhost:18082/api/client/http-interface/round-trip` |
| 14 | OpenAPI / Swagger UI (springdoc 3.2.0) | `openapi/OpenApiConfig` | mở <http://localhost:18082/swagger-ui.html> |

Phần dùng chung: `store/*` (entity, repository, service, dữ liệu mẫu).

---

## 5. Chi tiết từng tính năng

### 5.1 Basics – `@RestController`, mapping, binding, status code

**File:** `basics/ProductController.java`, `basics/RequestBindingDemoController.java`, `basics/ProductQuery.java`

`@RestController` = `@Controller` + `@ResponseBody`: giá trị trả về được ghi thẳng vào body qua
`HttpMessageConverter`. `@RequestMapping("/api/products")` ở class là tiền tố chung;
`@GetMapping/@PostMapping/@PutMapping/@PatchMapping/@DeleteMapping` là viết tắt của
`@RequestMapping(method = …)`.

```java
@GetMapping("/{id:\\d+}")                 // regex: chỉ chữ số ⇒ /api/products/abc là 404
public ProductResponse get(@PathVariable long id) { ... }

@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
public ResponseEntity<ProductResponse> create(@Validated(OnCreate.class) @RequestBody ProductRequest request) {
    Product saved = productService.create(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()   // http://host:port/api/products
            .path("/{id}").buildAndExpand(saved.getId()).toUri();
    return ResponseEntity.created(location)                           // 201 + Location
            .eTag(String.valueOf(saved.getVersion()))
            .body(ProductMapper.toResponse(saved));
}

@DeleteMapping("/{id:\\d+}")
@ResponseStatus(HttpStatus.NO_CONTENT)                                // 204
public void delete(@PathVariable long id) { productService.delete(id); }
```

Request / response mẫu:

```http
POST /api/products
Content-Type: application/json

{"sku":"LAP-0500","name":"Laptop curl","category":"LAPTOP","price":799.5,"stock":4}

HTTP/1.1 201
Location: http://localhost:18082/api/products/31
ETag: "0"
Content-Type: application/json
{ "id": 31, "sku": "LAP-0500", ..., "version": 0 }
```

Lấy dữ liệu từ các phần của request (`RequestBindingDemoController`):

| Annotation | Lấy từ | Ví dụ |
|---|---|---|
| `@PathVariable` | đoạn path, hỗ trợ regex `{year:\d{4}}` | `/api/basics/paths/2026/11/report-sales.pdf` |
| `@RequestParam` | query string; `required`, `defaultValue`, `Optional`, `List`, `Map` | `/api/basics/params?name=An&tags=a&tags=b&ids=1,2,3` |
| `@RequestHeader` | header; một header, có mặc định, hoặc `HttpHeaders` toàn bộ | `/api/basics/headers` |
| `@CookieValue` | cookie | `curl -b "theme=dark" .../api/basics/cookies` |
| `@MatrixVariable` | `;key=v` trong đoạn path | `/api/basics/matrix/shirts;color=red,blue;size=M/reviews` |
| `@ModelAttribute` | nhiều query param ⇒ một record | `/api/basics/search?q=mac&category=LAPTOP&tags=new` |
| `@RequestBody` | body JSON/XML | POST/PUT/PATCH |

**HEAD/OPTIONS:** Spring tự trả lời. `curl -I .../api/products/1` (chỉ header);
`curl -i -X OPTIONS .../api/products` ⇒ `Allow: POST,GET,HEAD,OPTIONS`.

**202 Accepted** cho tác vụ chạy lâu: `POST /api/basics/reports` ⇒ 202 + `Location` tới job + `Retry-After`.

**Mẹo:**
* URL dùng danh từ số nhiều, chữ thường, gạch ngang: `/api/order-items`, không dùng `/api/getOrderItems`.
* POST tạo mới ⇒ **201 + Location**; DELETE ⇒ **204**; GET không thấy ⇒ **404**.
* **Idempotent:** GET, PUT, DELETE gọi lại N lần thì trạng thái server như gọi 1 lần ⇒ client được retry.
  POST không idempotent (gọi 2 lần tạo 2 bản ghi) – muốn retry an toàn hãy dùng header `Idempotency-Key`.
  Ở đây DELETE trả 204 cả khi bản ghi đã bị xoá trước đó.
* Constructor injection, không cần `@Autowired` khi chỉ có 1 constructor.

---

### 5.2 DTO, Jackson 3, `@JsonView`, content negotiation

**File:** `dto/ProductRequest`, `ProductPatchRequest`, `ProductResponse`, `Views`, `JacksonShowcase`, `DtoDemoController`

**Không trả entity ra API.** Entity gắn với cấu trúc bảng (có `@Version`, quan hệ lazy…). DTO là
"hợp đồng" với client, dùng **Java record** cho gọn và bất biến.

**Jackson 3** (Boot 4): lớp xử lý chuyển sang package `tools.jackson.*` (bean được inject là
`JsonMapper` bất biến), **nhưng annotation vẫn là `com.fasterxml.jackson.annotation.*`** – không phải
đổi `@JsonProperty`, `@JsonFormat`…; annotation XML ở `tools.jackson.dataformat.xml.annotation`.

```java
@JsonPropertyOrder({"id", "sku", "name", ...})
@JacksonXmlRootElement(localName = "product")
public record ProductResponse(
        @JsonView(Views.Summary.class) Long id,
        @JsonView(Views.Summary.class)
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,          // "1999.00"
        @JsonView(Views.Summary.class) @JsonProperty("in_stock") boolean inStock,
        @JsonView(Views.Detail.class)
        @JsonFormat(pattern = "dd/MM/yyyy HH:mm:ss", timezone = "Asia/Ho_Chi_Minh") Instant createdAt,
        ...) {}
```

| Annotation | Tác dụng | Xem |
|---|---|---|
| `@JsonProperty("product_name")` | đổi tên field | `GET /api/dto/jackson` |
| `@JsonProperty(access = WRITE_ONLY)` | chỉ nhận vào, không trả ra (mật khẩu) | `JacksonShowcase.secretToken` |
| `@JsonIgnore` | bỏ hẳn field | `JacksonShowcase.internalCostPrice` |
| `@JsonInclude(NON_NULL)` | ẩn field null | `JacksonShowcase.optionalNote` |
| `@JsonFormat(pattern = "dd/MM/yyyy")` | định dạng ngày | `releaseDate: "30/10/2026"` |
| `@JsonView` | nhiều "hình dạng" cho một DTO | `/api/dto/products/1/summary` vs `/detail` |

> ⚠ **Jackson 3 thay đổi mặc định:** `DEFAULT_VIEW_INCLUSION = false` (field không gắn view bị bỏ khi có
> view), `FAIL_ON_NULL_FOR_PRIMITIVES = true` (nên dùng `Integer` thay `int` trong DTO đầu vào), ngày giờ
> mặc định ra chuỗi ISO-8601 thay vì timestamp.

**Content negotiation** – server chọn định dạng trả về theo `Accept` (hoặc `?format=xml` vì đã bật
`spring.mvc.contentnegotiation.favor-parameter=true`). Có `tools.jackson.dataformat:jackson-dataformat-xml`
trên classpath ⇒ Boot tự đăng ký converter XML.

```bash
curl -H "Accept: application/xml" localhost:18082/api/dto/products/1
<product>
  <id>1</id>
  <sku>LAP-0001</sku>
  <name>MacBook Pro 14</name>
  ...
curl -H "Accept: text/csv" localhost:18082/api/dto/products/1      # 406 – produces chỉ có JSON, XML
curl -X POST localhost:18082/api/dto/echo -H "Content-Type: text/plain" -d abc   # 415 – consumes
```

* `produces` = server **trả được** gì (so với `Accept`) ⇒ không khớp **406 Not Acceptable**.
* `consumes` = server **nhận được** gì (so với `Content-Type`) ⇒ không khớp **415 Unsupported Media Type**.

---

### 5.3 Validation

**File:** `dto/ProductRequest`, `validation/*`

| Kỹ thuật | Ở đâu | Lỗi ném ra |
|---|---|---|
| `@Valid @RequestBody` | `OrderController#create` | `MethodArgumentNotValidException` |
| Validation group `@Validated(OnCreate.class)` | `ProductController#create/replace` | `MethodArgumentNotValidException` |
| Nested `@Valid` + `List<@Valid X>` | `OrderRequest` | `MethodArgumentNotValidException` (đường dẫn `lines[0].quantity`) |
| Ràng buộc chéo `@AssertTrue isXxx()` | `OrderRequest#isSkusUnique`, `ProductFilter#isPriceRangeValid` | như trên |
| Custom constraint `@Sku` + `SkuValidator` | `validation/Sku*` | như trên |
| Ràng buộc trên `@PathVariable/@RequestParam/@RequestHeader` (built-in Spring 6.1+) | `ValidationDemoController` | `HandlerMethodValidationException` |
| `@Validated` trên class controller (cách cũ, AOP) | `LegacyValidatedController` | `ConstraintViolationException` |
| `@Validated` trên service (method validation) | `PriceCalculator` | `ConstraintViolationException` |

**Validation group:**

```java
public interface OnCreate extends Default {}   // extends Default: các ràng buộc không ghi group vẫn chạy!

public record ProductRequest(
        @NotBlank(groups = OnCreate.class) @Sku(groups = OnCreate.class)
        @Null(groups = OnUpdate.class, message = "Không được đổi SKU khi cập nhật")
        String sku,
        @NotBlank @Size(min = 2, max = 100) String name, ...) {}
```

**Custom constraint:**

```java
@Constraint(validatedBy = SkuValidator.class)
@Target({FIELD, METHOD, PARAMETER, RECORD_COMPONENT, TYPE_USE})
@Retention(RUNTIME)
public @interface Sku {
    String message() default "{product.sku.invalid}";   // tra trong ValidationMessages.properties
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

Response mẫu (nested):

```json
POST /api/orders  {"customerEmail":"khong-phai-email","shippingAddress":{"city":"","zipCode":"12",...},
                   "lines":[{"sku":"LAP-0001","quantity":0},{"sku":"ZZZ-0001","quantity":1}]}

HTTP/1.1 400   Content-Type: application/problem+json
{
  "type": "https://api.example.com/problems/validation-error",
  "title": "Dữ liệu không hợp lệ",
  "status": 400,
  "detail": "Có 5 lỗi ở dữ liệu gửi lên",
  "instance": "/api/orders",
  "errors": [
    { "field": "lines[0].quantity", "rejectedValue": "0", "message": "Số lượng tối thiểu là 1" },
    { "field": "lines[1].sku", "rejectedValue": "ZZZ-0001", "message": "Tiền tố SKU 'ZZZ' không thuộc danh mục nào ..." },
    { "field": "shippingAddress.zipCode", ... }, ...
  ],
  "timestamp": "...", "requestId": "b3c1a098"
}
```

**Mẹo:**
* Spring khuyên **bỏ `@Validated` khỏi controller** để dùng method validation built-in (lỗi tích hợp
  với ProblemDetail). Giữ `@Validated` cho service.
* 400 = sai cú pháp/ràng buộc; **422** = đúng cú pháp nhưng sai nghiệp vụ (SKU không tồn tại, xem
  `OrderService`); **409** = xung đột trạng thái (hết hàng).
* Gọi nội bộ `this.method()` trong cùng bean không qua proxy ⇒ không có method validation.

---

### 5.4 Xử lý lỗi – `@RestControllerAdvice` + ProblemDetail (RFC 9457)

**File:** `error/*`

ProblemDetail là body lỗi chuẩn, content type `application/problem+json`:
`type` (URI mã lỗi), `title`, `status`, `detail`, `instance` + property tuỳ ý.

`GlobalExceptionHandler extends ResponseEntityExceptionHandler` – lớp cha đã xử lý ~20 exception của
Spring MVC (400 thiếu param, 405, 406, 415, 404 route không tồn tại, 413 upload quá cỡ, 503 async
timeout, `ErrorResponseException`, `ResponseStatusException`…). Ta override để:

* `handleMethodArgumentNotValid` / `handleHandlerMethodValidationException` ⇒ thêm mảng `errors[]`.
* `handleHttpMessageNotReadable` ⇒ thông báo thân thiện khi JSON hỏng.
* `createResponseEntity` ⇒ điểm hội tụ, thêm `timestamp` + `requestId` vào **mọi** ProblemDetail.
* `@ExceptionHandler` riêng cho `OutOfStockException` (409), `ConstraintViolationException` (400),
  `PropertyReferenceException` (sort sai ⇒ 400), `ObjectOptimisticLockingFailureException` (409), và
  `Exception` (500 chung chung, không lộ chi tiết; tôn trọng `@ResponseStatus`).

Ba cách phát sinh lỗi có ProblemDetail:

```java
// 1. Exception tự mang ProblemDetail
public class ProductNotFoundException extends ErrorResponseException {
    public ProductNotFoundException(long id) {
        super(HttpStatus.NOT_FOUND, problem("Không tìm thấy sản phẩm có id = " + id, "productId", id), null);
    }
}
// 2. Exception thuần + @ExceptionHandler trong advice (OutOfStockException ⇒ 409)
// 3. Nhanh gọn tại chỗ
throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem báo cáo doanh thu");
```

| Thử | Kết quả |
|---|---|
| `curl -i localhost:18082/api/errors/response-status` | 403 |
| `curl -i localhost:18082/api/errors/error-response` | 402 + `balance`, `required` |
| `curl -i localhost:18082/api/errors/out-of-stock` | 409 + `sku`, `requested`, `available` |
| `curl -i localhost:18082/api/errors/gone` | 410 (`@ResponseStatus`) |
| `curl -i localhost:18082/api/errors/unexpected` | 500 không lộ message nội bộ |
| `curl -i -X DELETE localhost:18082/api/errors/unexpected` | 405 |
| `curl -i localhost:18082/api/khong-ton-tai` | 404 (`NoResourceFoundException`) |

`spring.mvc.problemdetails.enabled=true`: Boot tự đăng ký một `ResponseEntityExceptionHandler`; vì
project đã có bean kiểu đó nên của Boot tự lùi. Thứ tự ưu tiên: `@ExceptionHandler` trong controller
(ví dụ `ClientDemoController`) > advice toàn cục. Lỗi xảy ra trong Filter (ngoài MVC) đi qua Boot
`/error` (`BasicErrorController`).

---

### 5.5 Phân trang, sắp xếp, lọc

**File:** `paging/CatalogController`, `paging/ProductFilter`, `store/ProductSpecifications`

```java
@GetMapping
public Page<ProductResponse> search(@Valid @ModelAttribute ProductFilter filter,
                                    @PageableDefault(size = 5, sort = "id") Pageable pageable) {
    return productService.search(filter.toSpecification(), pageable).map(ProductMapper::toResponse);
}
```

* `?page=0&size=3&sort=price,desc&sort=name` ⇒ `Pageable` (trang bắt đầu từ 0; `max-page-size=50`).
* Lọc động: mỗi param ⇒ một `Specification`, param null bị bỏ qua (`ProductSpecifications.allOf`).
* `spring.data.web.pageable.serialization-mode=via-dto` ⇒ `Page` tự thành `PagedModel` – JSON ổn định:

```json
GET /api/catalog/products?category=LAPTOP&sort=price,desc&size=2
{
  "content": [ { "sku": "LAP-0001", "price": "1999.00", ... }, { "sku": "LAP-0003", ... } ],
  "page": { "size": 2, "number": 0, "totalElements": 8, "totalPages": 4 }
}
```

* `/paged-model` – bọc thủ công `new PagedModel<>(page)` + `@SortDefault.SortDefaults`.
* `/slice` – `Slice`: không chạy `COUNT`, chỉ biết `hasNext` ⇒ rẻ, hợp infinite scroll.
* Sort theo thuộc tính không tồn tại ⇒ 400 (thay vì 500); `minPrice > maxPrice` ⇒ 400.

**Mẹo:** luôn giới hạn `size`; có sort mặc định để kết quả ổn định; bảng lớn dùng Slice hoặc phân
trang theo con trỏ (keyset: `?after=<id>`) thay vì `OFFSET` lớn.

---

### 5.6 HATEOAS

**File:** `hateoas/HateoasProductController`, `hateoas/ProductModelAssembler`

`spring-boot-starter-hateoas` **tương thích Boot 4.1.2** (Spring HATEOAS 3.1.3, dùng Jackson 3). Response
dạng HAL (`application/hal+json`):

```json
GET /api/hateoas/products/1
{
  "id": 1, "sku": "LAP-0001", "name": "MacBook Pro 14", ...,
  "_links": {
    "self":          { "href": "http://localhost:18082/api/hateoas/products/1" },
    "products":      { "href": "http://localhost:18082/api/hateoas/products" },
    "same-category": { "href": "http://localhost:18082/api/hateoas/products/category/LAPTOP" },
    "order":         { "href": "http://localhost:18082/api/orders", "title": "Đặt mua sản phẩm này (POST)" }
  }
}
```

```java
EntityModel.of(dto,
    linkTo(methodOn(HateoasProductController.class).one(id)).withSelfRel(), ...);
if (product.getStock() > 0) model.add(linkTo(methodOn(OrderController.class).create(null)).withRel("order"));
```

* `EntityModel` (1 phần tử), `CollectionModel` (danh sách, nằm trong `_embedded`), `PagedModel` của
  HATEOAS (+ link `first/prev/next/last`) tạo bằng `PagedResourcesAssembler`.
* `GET /api/hateoas` là "cửa vào": client chỉ cần biết URL này.
* Link có điều kiện: sản phẩm id 3 hết hàng ⇒ không có link `order`.

---

### 5.7 API versioning (Boot 4 / Spring Framework 7)

**File:** `versioning/*`, `application.properties`

```java
@GetMapping(path = "/{id}", version = "1.0")   ProductV1 v1(...)
@GetMapping(path = "/{id}", version = "2.0+")  ProductV2 v2(...)   // 2.0 và mọi bản sau
```

```properties
spring.mvc.apiversion.use.header=X-API-Version
spring.mvc.apiversion.use.query-parameter=api-version
spring.mvc.apiversion.use.media-type-parameter[application/json]=v
spring.mvc.apiversion.default=1.0
spring.mvc.apiversion.supported=1.0,2.0
```

Version trong path dùng bean `PathApiVersionResolver(1, predicate)` (chỉ áp cho `/api/v{n}/...`) và
deprecation dùng bean `StandardApiVersionDeprecationHandler` – Boot tự nhặt các bean này (`ApiVersionConfig`).

| Request | Kết quả |
|---|---|
| `curl -i localhost:18082/api/versioning/products/1` | v1 (`price` là số) + header `Deprecation`, `Sunset`, `Link: <...>; rel="deprecation"` |
| `curl -H "X-API-Version: 2.0" ...` | v2 (`price: {amount, currency}`) |
| `curl ".../api/versioning/products/1?api-version=2.0"` | v2 |
| `curl -H "Accept: application/json;v=2.0" ...` | v2 |
| `curl localhost:18082/api/v2/products/1` | v2 (version trong path) |
| `curl -H "X-API-Version: 9.0" ...` | 400 `Invalid API version` |

Mapping không khai báo `version` (mọi controller khác) khớp với mọi version. Phía client cũng khai báo
version được: `@GetExchange(version = "2.0")` + `ApiVersionInserter` (xem 5.13).

---

### 5.8 HTTP caching & optimistic concurrency

**File:** `caching/CachingController`, `caching/CachingConfig`

```java
return ResponseEntity.ok()
        .eTag(String.valueOf(p.getVersion()))             // "0"
        .lastModified(p.getUpdatedAt())
        .cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).mustRevalidate().cachePrivate())
        .body(dto);                                       // Spring tự so If-None-Match ⇒ 304
```

```text
curl -i localhost:18082/api/cache/products/1
HTTP/1.1 200
Cache-Control: max-age=60, must-revalidate, private
Last-Modified: Sat, 28 Nov 2026 11:25:09 GMT
ETag: "0"

curl -i -H 'If-None-Match: "0"' localhost:18082/api/cache/products/1
HTTP/1.1 304
```

| Cách | Tiết kiệm |
|---|---|
| `ResponseEntity.eTag()/lastModified()` | băng thông (vẫn đọc DB, dựng DTO) |
| `WebRequest.checkNotModified(etag, lastModified)` rồi `return null` (`/manual`) | băng thông + serialize |
| `ShallowEtagHeaderFilter` (`/api/cache/shallow/**`) – MD5 của body | chỉ băng thông, không cần sửa code |
| `CacheControl.noStore()` (`/no-store`) | – cấm cache dữ liệu nhạy cảm |

**If-Match ⇒ 412:** `PUT /api/cache/products/{id}` bắt buộc `If-Match: "<etag>"`. Thiếu ⇒ **428**; sai
phiên bản ⇒ **412** (chống "lost update"). ETag lấy từ cột JPA `@Version`; ở tầng DB, `@Version` còn bắt
trường hợp 2 transaction ghi đồng thời ⇒ `ObjectOptimisticLockingFailureException` ⇒ 409.

```text
PUT ... If-Match: "0"  ⇒ 200, ETag: "1"
PUT ... If-Match: "0"  ⇒ 412 {"title":"Phiên bản không khớp","expectedVersion":0,"currentVersion":1}
```

---

### 5.9 CORS

**File:** `cors/CorsConfig` (toàn cục), `cors/CorsDemoController` (`@CrossOrigin`)

```java
registry.addMapping("/api/**")
        .allowedOrigins("http://localhost:3000")
        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        .exposedHeaders("Location", "ETag", "X-Request-Id")   // JS được đọc các header này
        .allowCredentials(true).maxAge(3600);
```

```bash
curl -i -X OPTIONS localhost:18082/api/products -H "Origin: http://localhost:3000" -H "Access-Control-Request-Method: POST"
# 200 + Access-Control-Allow-Origin: http://localhost:3000
curl -i -X OPTIONS localhost:18082/api/products -H "Origin: http://evil.example" -H "Access-Control-Request-Method: POST"
# 403 Invalid CORS request
curl -i localhost:18082/api/cors/partner -H "Origin: https://partner.example.com"   # nhờ @CrossOrigin
```

CORS chỉ là luật của trình duyệt – curl/Postman không bị chặn. Không dùng `allowedOrigins("*")` cùng
`allowCredentials(true)`. Có Spring Security thì bật `http.cors(...)`.

---

### 5.10 Cross-cutting: Filter, Interceptor, ArgumentResolver, MessageConverter, Converter/Formatter

**File:** `crosscutting/*`

| Thành phần | Class | Làm gì | Thử |
|---|---|---|---|
| Servlet `Filter` | `RequestIdFilter` | đọc/sinh `X-Request-Id`, đưa vào MDC (mọi dòng log có `[id]`), request attribute, header response | `curl -i -H "X-Request-Id: abc-123" .../api/crosscutting/request-id` |
| `HandlerInterceptor` | `TimingInterceptor` | log `GET /api/products/1 -> 200 [ProductController#get] 12 ms` | xem console |
| `HandlerMethodArgumentResolver` | `CurrentUserArgumentResolver` + `@CurrentUser` | header `X-User-Id`, `X-User-Roles` ⇒ `UserInfo` | `curl -H "X-User-Id: an" -H "X-User-Roles: ADMIN" .../api/crosscutting/me` (thiếu ⇒ 401) |
| `HttpMessageConverter` | `CsvHttpMessageConverter` | mọi `Collection` ⇒ `text/csv` khi client xin | `curl -H "Accept: text/csv" .../api/products` |
| `Converter` | `StringToCategoryConverter` | `laptop`, `LAP`, `may-tinh`, `sach` ⇒ enum | `curl .../api/crosscutting/categories/sach/products` |
| `Formatter` | `DateRangeFormatter` | `2026-01-01..2026-06-30` ⇒ `DateRange` | `curl ".../api/crosscutting/orders?period=2026-01-01..2026-06-30"` |

Đăng ký trong `WebConfig implements WebMvcConfigurer`. Spring Framework 7 có API mới cho converter:

```java
@Override
public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
    // thêm vào CUỐI danh sách ⇒ Accept: */* vẫn ra JSON; addCustomConverter() thì đặt lên ĐẦU
    builder.configureMessageConvertersList(converters -> converters.add(new CsvHttpMessageConverter()));
}
```

**Filter vs Interceptor:** Filter (chuẩn Servlet) chạy trước `DispatcherServlet`, thấy mọi request, không
biết controller. Interceptor chạy trong Spring MVC, biết `HandlerMethod`. **Không dùng `@EnableWebMvc`**
trong Boot – nó tắt auto-config MVC.

---

### 5.11 Upload / download file

**File:** `files/FileController`, `files/FileStorageService`

```java
@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
public ResponseEntity<StoredFile> upload(@RequestParam("file") MultipartFile file) { ... 201 + Location }

@PostMapping("/batch")         List<StoredFile> uploadMany(@RequestParam("files") List<MultipartFile> files)
@PostMapping("/with-metadata") ... (@RequestPart("file") MultipartFile file, @RequestPart("meta") FileMeta meta)

@GetMapping("/{filename}")
public ResponseEntity<Resource> download(@PathVariable String filename, @RequestParam(defaultValue = "false") boolean inline) {
    ContentDisposition cd = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
            .filename(filename, StandardCharsets.UTF_8).build();   // filename*=UTF-8''... cho tên tiếng Việt
    return ResponseEntity.ok().contentType(type).header(HttpHeaders.CONTENT_DISPOSITION, cd.toString()).body(resource);
}
```

```bash
curl -i -F "file=@pom.xml" localhost:18082/api/files                        # 201, Location: .../api/files/pom.xml
curl -F "files=@pom.xml" -F "files=@README.md" localhost:18082/api/files/batch
curl -F "file=@pom.xml" -F 'meta={"description":"cấu hình","tags":["maven"]};type=application/json' localhost:18082/api/files/with-metadata
curl -OJ localhost:18082/api/files/pom.xml                                   # Content-Disposition: attachment
curl -F "file=@file-3MB.bin" localhost:18082/api/files                       # 413 Content Too Large
```

Giới hạn: `spring.servlet.multipart.max-file-size=2MB`, `max-request-size=5MB`;
`server.tomcat.max-swallow-size` để Tomcat trả được 413 gọn gàng. **Bảo mật:** không tin tên file
(chống `../` path traversal – `FileStorageService.safeName/resolve`), giới hạn kích thước, kiểm tra loại
file bằng nội dung nếu quan trọng. File lưu ở `${java.io.tmpdir}/spring-rest-demo-uploads`.

---

### 5.12 Async & streaming

**File:** `async/AsyncController`

| Endpoint | Kiểu | Ghi chú |
|---|---|---|
| `/api/async/callable` | `Callable<T>` | Spring chạy trên `applicationTaskExecutor`; response cho thấy 2 thread khác nhau |
| `/api/async/deferred` | `DeferredResult<T>` | thread khác gọi `setResult` sau 1s; `?timeoutMs=300` ⇒ `onTimeout` ⇒ 503 |
| `/api/async/compare?a=1&b=2` | `CompletableFuture<T>` | lấy 2 sản phẩm song song rồi gộp; id sai ⇒ 404 (exception gốc được "mở" ra) |
| `/api/async/sse` | `SseEmitter` | `text/event-stream`, sự kiện có `id`, `event`, `data`, `retry` |
| `/api/async/ndjson` | `ResponseBodyEmitter` | `application/x-ndjson`, mỗi dòng một JSON |
| `/api/async/stream` | `StreamingResponseBody` | ghi thẳng `OutputStream`, `flush()` từng dòng |

```text
curl -N localhost:18082/api/async/sse?count=2
id:1
event:price
data:{"sku":"LAP-0001","price":1011}
retry:3000

id:2
...
event:done
data:hết
```

Timeout mặc định `spring.mvc.async.request-timeout=30s`. Project bật **virtual threads**
(`spring.threads.virtual.enabled=true`) – Tomcat và task executor dùng virtual thread nên code chặn
cũng rẻ; async MVC vẫn cần cho streaming/SSE và chờ sự kiện. Lưu ý NDJSON/SSE dùng `ObjectWriter` không
thụt lề vì `indent-output` đang bật toàn cục.

---

### 5.13 HTTP clients: RestClient, HTTP Interface, RestTemplate

**File:** `client/*` – mọi client gọi lại **chính app này** (`app.self-base-url`) nên chạy offline.

**RestClient** (lựa chọn mặc định hiện nay):

```java
restClient.get().uri("/api/products/{id}", id)
        .retrieve()
        .onStatus(s -> s.value() == 404, (req, res) -> { throw new RemoteProductNotFoundException(id); })
        .body(RemoteProduct.class);

restClient.get().uri("/api/products/{id}", id)
        .exchange((req, res) -> res.getStatusCode().is2xxSuccessful()
                ? res.bodyTo(RemoteProduct.class) : res.bodyTo(ProblemDetail.class));   // tự xử lý mọi status

restClient.post().uri("/api/products").body(map).retrieve().toEntity(RemoteProduct.class);  // đọc Location
```

**HTTP Interface + `@ImportHttpServices` (Boot 4):**

```java
@HttpExchange("/api")
public interface ProductClient {
    @GetExchange("/products/{id}") RemoteProduct get(@PathVariable long id);
    @PostExchange("/products") ResponseEntity<RemoteProduct> create(@RequestBody Map<String, Object> body);
    @GetExchange(url = "/versioning/products/{id}", version = "2.0") Map<String, Object> getV2(@PathVariable long id);
}

@ImportHttpServices(group = "self", types = ProductClient.class)     // proxy thành bean
// spring.http.serviceclient.self.base-url=http://localhost:${server.port}
// RestClientHttpServiceGroupConfigurer: builder.apiVersionInserter(ApiVersionInserter.useHeader("X-API-Version"))
// (hoặc property spring.http.serviceclient.self.apiversion.insert.header=X-API-Version)
```

**RestTemplate** (legacy, chế độ bảo trì): `RestTemplateBuilder` ở Boot 4 nằm trong
`org.springframework.boot.restclient`. Cần starter `spring-boot-starter-restclient`.

```bash
curl localhost:18082/api/client/rest-client/products/1
curl -i localhost:18082/api/client/rest-client/products/9999     # 404 qua @ExceptionHandler cục bộ
curl localhost:18082/api/client/rest-client/exchange/9999        # {"status":404,"problemTitle":"Không tìm thấy sản phẩm",...}
curl -X POST localhost:18082/api/client/rest-client/round-trip   # tạo ⇒ đọc Location ⇒ xoá
curl localhost:18082/api/client/http-interface/round-trip        # 201 ⇒ GET v2 ⇒ 204
curl localhost:18082/api/client/rest-template/products/1
```

Client dùng model riêng `RemoteProduct` (chỉ field cần) – "tolerant reader": server thêm field không làm
vỡ client. Luôn đặt timeout (`spring.http.serviceclient.self.read-timeout=5s`).

---

### 5.14 OpenAPI / Swagger UI

**File:** `openapi/OpenApiConfig`, annotation `@Tag/@Operation/@ApiResponse` trong `ProductController`,
`@ParameterObject` trong `CatalogController`.

**springdoc-openapi 3.x hỗ trợ Spring Boot 4** (đã kiểm tra trên Maven Central: `3.2.0` được build với
`spring-boot-starter-parent 4.1.2`; dòng 2.x chỉ dành cho Boot 3). Swagger UI:
<http://localhost:18082/swagger-ui.html>, đặc tả: <http://localhost:18082/v3/api-docs>. springdoc đọc cả
ràng buộc Bean Validation để sinh `required`, `maxLength`…

---

## 6. Test

`mvn test` ⇒ **26 test, tất cả pass.**

| Class | Loại | Kiểm tra |
|---|---|---|
| `basics/ProductControllerTest` (11) | `@WebMvcTest` + `MockMvcTester` + `@MockitoBean` | JSON, 404 ProblemDetail, regex path, 201 + Location + ETag, 400 field errors, validation group, JSON hỏng, 415, 204, CSV/XML, OPTIONS |
| `validation/ValidationWebTest` (5) | `@WebMvcTest` | nested errors, `@AssertTrue`, `@Sku`, method validation, phần tử List |
| `RestApiIntegrationTest` (10) | `@SpringBootTest(DEFINED_PORT 28082)` + `RestTestClient` | CRUD, 409, pagination, ETag/304/428/412, shallow ETag, versioning, HATEOAS, HTTP clients, cross-cutting, CORS, OpenAPI |

```java
@WebMvcTest(ProductController.class)         // org.springframework.boot.webmvc.test.autoconfigure (Boot 4)
class ProductControllerTest {
    @Autowired MockMvcTester mvc;
    @MockitoBean ProductService productService;   // thay @MockBean (đã bị loại ở Boot 4)

    assertThat(mvc.get().uri("/api/products/99"))
        .hasStatus(HttpStatus.NOT_FOUND)
        .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
        .bodyJson().hasPathSatisfying("$.productId", v -> assertThat(v).isEqualTo(99));
}

@SpringBootTest(webEnvironment = DEFINED_PORT, properties = "server.port=28082")
@AutoConfigureRestTestClient                  // Boot 4: bean RestTestClient trỏ tới server
class RestApiIntegrationTest {
    @Autowired RestTestClient client;
    client.get().uri("/api/cache/products/2").header("If-None-Match", etag).exchange().expectStatus().isNotModified();
}
```

Test starter Boot 4: `spring-boot-starter-webmvc-test` (MockMvc, JUnit, AssertJ, Mockito) và
`spring-boot-resttestclient` (`RestTestClient`, `TestRestTemplate`).

---

## 7. Best practices tổng hợp

**Status code hay dùng**

| Code | Khi nào |
|---|---|
| 200 OK | GET/PUT/PATCH thành công có body |
| 201 Created | POST tạo mới – kèm `Location` |
| 202 Accepted | nhận yêu cầu, xử lý sau |
| 204 No Content | DELETE / thành công không body |
| 304 Not Modified | conditional GET, tài nguyên không đổi |
| 400 Bad Request | sai cú pháp / ràng buộc |
| 401 Unauthorized | chưa xác thực |
| 403 Forbidden | đã xác thực, không đủ quyền |
| 404 Not Found | không có tài nguyên / route |
| 405 Method Not Allowed | sai HTTP method (kèm `Allow`) |
| 406 Not Acceptable | không tạo được định dạng client xin |
| 409 Conflict | xung đột trạng thái (trùng, hết hàng, sửa đồng thời) |
| 412 Precondition Failed | `If-Match` không khớp |
| 413 Content Too Large | body/upload quá lớn |
| 415 Unsupported Media Type | `Content-Type` không hỗ trợ |
| 422 Unprocessable Content | đúng cú pháp, sai quy tắc nghiệp vụ |
| 428 Precondition Required | bắt buộc gửi `If-Match` |
| 500 / 503 | lỗi server / tạm thời không phục vụ (timeout) |

**Đặt tên & thiết kế**
* Danh từ số nhiều, chữ thường, gạch ngang; quan hệ lồng tối đa 1 cấp: `/api/orders/{id}/lines`.
* Lọc/sắp xếp/phân trang bằng query param; luôn có giới hạn `size`.
* Hành động không phải CRUD: sub-resource dạng danh từ (`POST /api/orders/{id}/cancellation`).
* Version API ngay từ đầu; thay đổi phá vỡ ⇒ version mới + `Deprecation`/`Sunset` cho bản cũ.

**An toàn & ổn định**
* DTO tách khỏi entity; validate mọi đầu vào; không lộ stack trace.
* Lỗi luôn dùng ProblemDetail, có `type` ổn định và `requestId`.
* Idempotency: GET/PUT/DELETE idempotent; POST cần `Idempotency-Key` nếu client retry.
* Optimistic concurrency bằng ETag + `If-Match`.
* `spring.jpa.open-in-view=false`; transaction ở service.
* HTTP client: luôn đặt timeout, xử lý 4xx/5xx rõ ràng.

---

## 8. Cấu trúc thư mục

```
SpringRest
├── .mvn/                       maven.config + settings-central.xml (tải từ Maven Central)
├── .run/                       run config IntelliJ (app + test)
├── pom.xml                     Boot 4.1.2, webmvc, validation, data-jpa, hateoas, restclient,
│                               jackson-dataformat-xml (Jackson 3), springdoc 3.2.0, h2
├── requests.http               mọi request mẫu (IntelliJ HTTP Client)
└── src
    ├── main/java/com/example/rest
    │   ├── RestDemoApplication.java
    │   ├── store/              Product, CustomerOrder, repository, Specification, service, DataInitializer
    │   ├── basics/             ProductController (CRUD), RequestBindingDemoController, ProductQuery
    │   ├── dto/                ProductRequest/Response, Views, JacksonShowcase, DtoDemoController
    │   ├── validation/         OnCreate/OnUpdate, @Sku, OrderRequest…, OrderController, ValidationDemoController,
    │   │                       LegacyValidatedController, PriceCalculator
    │   ├── error/              GlobalExceptionHandler, exceptions, ProblemTypes, ErrorDemoController
    │   ├── paging/             CatalogController, ProductFilter
    │   ├── hateoas/            HateoasProductController, ProductModelAssembler
    │   ├── versioning/         VersionedProductController, PathVersionedProductController, ApiVersionConfig
    │   ├── caching/            CachingController, CachingConfig (ShallowEtagHeaderFilter)
    │   ├── cors/               CorsConfig, CorsDemoController
    │   ├── crosscutting/       Filter, Interceptor, @CurrentUser resolver, CSV converter, Converter, Formatter, WebConfig
    │   ├── files/              FileController, FileStorageService
    │   ├── async/              AsyncController
    │   ├── client/             ProductClient (@HttpExchange), HttpClientConfig, ClientDemoController
    │   └── openapi/            OpenApiConfig
    ├── main/resources
    │   ├── application.properties      (mọi property đều có chú thích)
    │   └── ValidationMessages.properties
    └── test/java/com/example/rest
        ├── basics/ProductControllerTest.java
        ├── validation/ValidationWebTest.java
        └── RestApiIntegrationTest.java
```

**Không có tính năng nào bị bỏ qua:** HATEOAS (`spring-boot-starter-hateoas` 4.1.2 / Spring HATEOAS 3.1.3)
và springdoc-openapi (3.2.0) đều có phiên bản tương thích Boot 4.1.2 trên Maven Central.
