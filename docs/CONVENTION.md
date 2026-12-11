# Coding Convention — `java-spring-template`

Quy ước bắt buộc khi phát triển mã nguồn trên template này và các dự án clone từ nó.  
Kiến trúc, vòng đời request, bảo mật và cơ chế AOP xem [ARCHITECTURE.md](ARCHITECTURE.md).  
Checklist trước khi dùng & lưu ý cần tránh xem [../AGENTS.md](../AGENTS.md).

---

## 1. Quy ước đặt tên

### Package & Module
- Package viết **chữ thường**; tên gói phân tách từ dùng snake_case khi cần (`common/aop/log_execution`) hoặc từ đơn (`identity`, `catalog`, `order`).
- Mọi class phải nằm dưới package gốc (`com.duync.template`) để Spring Boot quét được component.

### Class / Interface

| Thành phần | Quy ước | Ví dụ |
| :--- | :--- | :--- |
| Entity | Danh từ số ít khớp bảng DB | `IdempotencyKey`, `User` |
| API interface | Hậu tố `Api`, đặt trong `controller/api/` | `UserApi` |
| Controller | Hậu tố `Controller`, `implements *Api` | `UserController` |
| Service interface | Hậu tố `Service` | `IdempotencyService` |
| Service impl | Hậu tố `Impl`, đặt trong `service/impl/` | `IdempotencyServiceImpl` |
| Contract liên module | Interface đặt trong `<module>/service/contract/` | `UserContractService` |
| Repository | Hậu tố `Repository` | `IdempotencyKeyRepository` |
| Custom repository | `XRepositoryCustom` trong `repository/custom/` + `Impl` trong `custom/impl/` | `UserRepositoryCustomImpl` |
| Request / Response DTO | Hậu tố `Request` / `Response` | `CreateOrderRequest`, `OrderResponse` |
| DTO nội bộ | Hậu tố `Dto`, đặt trong `model/dto/` | `IdempotencyAcquireDto` |
| Mapper | Hậu tố `Mapper` (MapStruct, `componentModel = "spring"`) | `UserMapper` |
| Config / Properties | Hậu tố `Config` / `Properties` | `SecurityConfig`, `CorsProperties` |
| Exception | Hậu tố `Exception` | `BusinessException` |
| Scheduled Job | Hậu tố `Job`, đặt trong `job/` | `IdempotencyCleanupJob` |
| AOP Aspect | Hậu tố `Aspect` | `IdempotencyAspect`, `LogExecutionAspect` |
| Test | Hậu tố `Test` | `IdempotencyAspectTest` |

### Method, Biến, Hằng số & URL
- **Method:** `camelCase`, bắt đầu bằng động từ (`tryAcquire`, `markCompleted`); hàm boolean bắt đầu bằng `is` / `has` / `can` (`hasRole`, `isSensitive`).
- **Biến collection:** số nhiều (`roles`, `permissions`); Map đặt theo mẫu `<value>By<key>` (`permissionsByRole`).
- **Hằng số:** `public static final` dạng `UPPER_SNAKE_CASE` đặt tập trung trong `CommonConst`, `CommonMessage` hoặc `constant/` của từng module — **không** khai báo rải rác ở đầu Service/Controller.
- **Enum:** tên PascalCase số ít, giá trị `UPPER_SNAKE_CASE` (`IdempotencyStatus.PROCESSING`).
- **REST Endpoint:** danh từ số nhiều `kebab-case`, không chứa động từ trong CRUD (`POST /orders`, `GET /orders/{id}`), hành động đặc thù dùng `POST /orders/{id}/approve`. Không tự gõ tiền tố phân hệ trên `@RequestMapping` vì `ModuleUrlPrefixConfig` tự gắn `/<packageName>`.
- **Comment:** dùng `//` tiếng Việt ngắn gọn giải thích **"tại sao"**, tránh lặp lại những gì tên hàm đã nói rõ.

---

## 2. Phân tầng & Ranh giới module

```text
Controller (implements Api) -> Service (@Transactional) -> Repository -> DB
```

- **Controller:** chỉ nhận request (`@Valid`), gọi đúng 1 service method và bọc kết quả bằng `apiResponseFactory.success(...)`. Không đặt logic nghiệp vụ hay `try/catch` trong Controller.
- **Service:** giữ toàn bộ logic nghiệp vụ và `@Transactional` (hàm chỉ đọc dùng `@Transactional(readOnly = true)`).
- **Repository:** chỉ chịu trách nhiệm truy vấn DB.
- **Ranh giới module:**
  - `common/` không được import bất kỳ module nghiệp vụ nào.
  - Module nghiệp vụ A cần gọi dữ liệu/hành động của module B trong cùng monolith thì chỉ gọi qua interface trong `B/service/contract/` (gắn `@NamedInterface("contract")`), không chọc thẳng vào `B/repository/` hay `B/service/impl/`.

---

## 3. Response chuẩn (`ApiResponse`)

- Mọi API đều trả về `ApiResponse<T>` dựng qua bean `ApiResponseFactory` (`success`, `error`) — **không** tự `new ApiResponse(...)` rải rác.
- Dữ liệu phân trang bọc trong `PageResponse.of(page)`.
- Khai báo rõ kiểu generic `T` (vd `ApiResponse<OrderResponse>`) để Swagger UI chính xác và `IdempotencyAspect` replay đúng kiểu thay vì rơi về `LinkedHashMap`.

---

## 4. Exception & Thông báo (`BaseException`)

Template dùng **`HttpStatus` + câu thông báo tiếng Việt** (tách ở `CommonMessage` và `<Module>Message`), **không** dùng bảng mã lỗi đánh số:

- Lỗi nghiệp vụ: `throw new BusinessException(HttpStatus.BAD_REQUEST, ...)`.
- Không tìm thấy bản ghi: `throw new ResourceNotFoundException(...)` (tự mang `HttpStatus.NOT_FOUND`).
- Lỗi gắn theo từng ô nhập liệu (form): truyền `Map<String, String> fieldErrors` vào `BusinessException` hoặc gọi `BusinessException.ofFieldErrors(status, fieldErrors)`.
- Lỗi hệ thống / DB (`BindException`, `ObjectOptimisticLockingFailureException`, `DataIntegrityViolationException`, 404/405/415, 500): để `GlobalExceptionHandler` xử lý tập trung.
- **Ngoại lệ ở tầng Filter (`UserAccessLoaderImpl`):** tài khoản bị khóa/ngừng hoạt động ném **`LockedException` / `DisabledException`** (`AccountStatusException`), **không** ném `BusinessException`.

---

## 5. Phân quyền (`@RequiresPermission`)

- Ưu tiên dùng meta-annotation thay cho `@PreAuthorize` dài dòng:
  - `@RequiresPermission("module:resource:action")` — cần đúng 1 quyền.
  - `@RequiresAnyPermission({"a:read", "b:read"})` — có ít nhất 1 quyền (`OR`).
  - `@RequiresAllPermission({"a:read", "a:export"})` — phải có đủ các quyền (`AND`).
- Quy ước mã quyền: `chữ_thường:chữ_thường` (hoặc `module:resource:action`), **không chứa dấu phẩy `,`** vì dấu phẩy dùng để tách mảng trong `@RequiresAnyPermission` / `@RequiresAllPermission`.
- Tài khoản mang role `ADMIN` (`CommonConst.ROLE_ADMIN`) tự động pass qua `PermissionChecker`.
- Phân quyền theo dữ liệu / kho / phòng ban (**Data Scope**) xử lý bằng điều kiện query hoặc logic trong Service, không nhồi vào annotation.

---

## 6. Sử dụng `@Idempotent` & `@LogExecution`

- **`@Idempotent`:**
  - Gắn lên các endpoint ghi quan trọng dễ bị bấm đúp hoặc retry mạng (`POST` tạo đơn, duyệt phiếu, xuất/nhập kho...).
  - Yêu cầu client gửi header `Idempotency-Key` (tối đa 100 ký tự). Với endpoint không bắt buộc, đặt `@Idempotent(required = false)`.
  - Nếu dùng tham số `HttpServletRequest` / `HttpServletResponse` / `BindingResult` / `MultipartFile` trên Controller, `IdempotencyAspect` đã tự xử lý an toàn khi hash payload.
- **`@LogExecution`:**
  - Mọi class trong `..controller..` **tự động được log**, không cần gắn lại `@LogExecution`.
  - Chỉ gắn `@LogExecution` lên method/class ở tầng `service` hoặc `job` khi cần theo dõi riêng, hoặc gắn `@LogExecution(logResponse = false)` trên Controller method nếu response body quá nhạy cảm/không cần in log.

---

## 7. DTO, Mapper & Chuẩn hóa đầu vào

- Tách riêng `*Request`, `*Response`, `*Dto`; **không** trả Entity JPA trực tiếp ra Controller.
- Dùng **MapStruct** (`mapper/`) để chuyển đổi Entity ↔ DTO (ignore tường minh `id`, các trường audit và `isDeleted` khi map từ Request sang Entity).
- `JacksonConfig` tự động chuẩn hóa mọi `String` đầu vào (Unicode NFC + `StringUtil.stripInvisible`, chuỗi rỗng/toàn khoảng trắng → `null`), **trừ các field có tên chứa `password`** được giữ nguyên ký tự gốc.

---

## 8. Database & Entity (DB-first)

- Chế độ mặc định là **`ddl-auto: validate`**: ứng dụng không tự tạo/sửa bảng bằng Hibernate.
- Không dùng `@OneToMany` / `@ManyToMany`; bảng trung gian tách thành Entity riêng; khóa ngoại liên module chỉ lưu ID logic (`Long`).
- Entity nghiệp vụ kế thừa `BaseEntity` và dùng xóa mềm (`CommonConst.NOT_DELETED = 0`, `CommonConst.DELETED = 1`).
- Bảng kỹ thuật tự dọn dẹp theo TTL (như `IdempotencyKey`) không kế thừa `BaseEntity` và được phép xóa cứng.

---

## 9. Logging & MDC

- Dùng `@Slf4j`, truyền tham số bằng `{}` (`log.info("id={}", id)`), **không** dùng `System.out.println` hay nối chuỗi `+` trong log.
- `MdcLoggingFilter` đã gắn sẵn `traceId` và `username` vào mỗi dòng log theo format trong `application.yaml`.
- Dùng `log.warn` cho lỗi nghiệp vụ / lỗi đầu vào dự kiến được; dùng `log.error("...", e)` kèm stack trace cho lỗi hệ thống bất thường.
- Không tự in mật khẩu, token, secret ra log thủ công.

---

## 10. Cấu hình, Bảo mật & Git Commit

- Mọi cấu hình thay đổi theo môi trường dùng `${ENV_VAR:default_value}` trong `application.yaml`; tuyệt đối không commit password/secret thật lên Git.
- Định dạng `git commit` bắt buộc:
  - Tính năng mới: `feat(<tên module/package>): <nội dung tiếng Việt>`
  - Sửa lỗi: `fix(<tên module/package>): <nội dung tiếng Việt>`
  - Viết / sửa test: `test(<tên module/package>): <nội dung tiếng Việt>`
  - Các loại khác (`refactor`, `docs`, `chore`, `build`, `style`...): **xác nhận trước với người dùng/maintainer** rồi mới commit.
