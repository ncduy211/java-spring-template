# Kiến trúc & Vòng đời — `java-spring-template`

Template nền dùng chung cho các dịch vụ backend **Java 21 + Spring Boot 4.0.x**, thiết kế theo hướng **Modular Monolith** sạch ranh giới ngay từ đầu và sẵn sàng mở rộng lên **Microservice**.

**Stack:** Java 21 · Spring Boot 4.0.10 · Spring Modulith 2.0.8 · Spring Security (OAuth2 Resource Server / Keycloak JWT) · MySQL 8 · Spring Data JPA (DB-first) · Flyway · Caffeine Cache · MapStruct · Apache POI · SpringDoc OpenAPI.

> Quy ước đặt tên, phân tầng, response, exception, logging và commit xem [CONVENTION.md](CONVENTION.md).  
> Checklist bắt buộc trước khi dùng & bẫy cần tránh khi code xem [../AGENTS.md](../AGENTS.md).

---

## 1. Cấu trúc thư mục

```text
src/main/java/com/duync/template/
│
├── Application.java                                // @SpringBootApplication, @EnableConfigurationProperties, @EnableScheduling, ghim timezone Asia/Ho_Chi_Minh
│
├── common/                                         // Hạ tầng dùng chung toàn hệ thống — hạn chế sửa trực tiếp từ module nghiệp vụ
│   ├── aop/
│   │   ├── idempotency/
│   │   │   ├── Idempotent.java                     // Annotation @Idempotent(ttlSeconds, lockSeconds, required) cho API ghi
│   │   │   └── IdempotencyAspect.java              // @Order(2): validate Idempotency-Key, hash payload SHA-256, replay generic ApiResponse
│   │   └── log_execution/
│   │       ├── LogExecution.java                   // Annotation @LogExecution(logResponse) đánh dấu class/method ngoài Controller
│   │       └── LogExecutionAspect.java             // @Order(1): tự log [REQUEST]/[RESPONSE]/[RESPONSE-ERROR], mask field nhạy cảm, truncate
│   ├── config/
│   │   ├── CacheConfig.java                        // @EnableCaching kích hoạt Caffeine Cache
│   │   ├── CorsProperties.java                     // @ConfigurationProperties(prefix = "app.cors") + @Validated
│   │   ├── JacksonConfig.java                      // Trim/NFC string ("" -> null, giữ nguyên password), format LocalDate/LocalDateTime (Jackson 3)
│   │   ├── JpaAuditingConfig.java                  // @EnableJpaAuditing + AuditorAware<String> (user JWT hoặc "system")
│   │   ├── OpenApiConfig.java                      // Swagger UI kèm nút Authorize Bearer JWT
│   │   └── SecurityConfig.java                     // SecurityFilterChain, CORS, @EnableMethodSecurity, bean static AnnotationTemplateExpressionDefaults
│   ├── constant/
│   │   ├── enums/
│   │   │   └── IdempotencyStatus.java              // PROCESSING, COMPLETED
│   │   ├── CommonConst.java                        // Hằng số kỹ thuật (soft-delete, traceId, JWT claims, ROLE_ADMIN, SHA-256, log mask)
│   │   └── CommonMessage.java                      // Thông báo lỗi/thành công tiếng Việt dùng chung
│   ├── entity/
│   │   ├── BaseEntity.java                         // @MappedSuperclass: id, createdBy/At, updatedBy/At, isDeleted = 0
│   │   └── IdempotencyKey.java                     // @Entity bảng sys_idempotency_keys (xóa cứng theo TTL, không kế thừa BaseEntity)
│   ├── exception/
│   │   ├── BaseException.java                      // RuntimeException nền mang HttpStatus + fieldErrors
│   │   ├── BusinessException.java                  // Lỗi nghiệp vụ + helper ofFieldErrors(...)
│   │   ├── ResourceNotFoundException.java          // Lỗi 404 NOT_FOUND
│   │   └── GlobalExceptionHandler.java             // @RestControllerAdvice: chuyển mọi exception tầng MVC thành ApiResponse
│   ├── job/
│   │   └── IdempotencyCleanupJob.java              // @Scheduled xóa key quá hạn TTL lúc 3h sáng mỗi ngày
│   ├── model/dto/
│   │   └── IdempotencyAcquireDto.java              // Kết quả xin khóa idempotency (acquired=true/false, recordId, httpStatus, responseBody)
│   ├── module/
│   │   ├── AppModule.java                          // Enum đăng ký phân hệ -> tiền tố URL & basePackage
│   │   └── ModuleUrlPrefixConfig.java              // WebMvcConfigurer tự gắn prefix /<packageName> cho mọi Controller theo AppModule
│   ├── observability/
│   │   └── MdcLoggingFilter.java                   // OncePerRequestFilter: bơm traceId (X-Request-Id) + username vào MDC, log 1 dòng [API]
│   ├── repository/
│   │   └── IdempotencyKeyRepository.java           // Query kèm @Lock(PESSIMISTIC_WRITE), xóa key hết hạn và xóa key lỗi
│   ├── response/
│   │   ├── ApiResponse.java                        // Khuôn JSON chuẩn: {transactionTime, code, message, traceId, data}
│   │   ├── ApiResponseFactory.java                 // Dựng success/error thống nhất, tự lấy traceId từ MDC
│   │   └── PageResponse.java                       // Khuôn phân trang từ Spring Data Page<T>
│   ├── security/
│   │   ├── KeycloakJwtAuthenticationConverter.java // Đọc sub + preferred_username -> gọi UserAccessLoader + RolePermissionCache -> GrantedAuthority
│   │   ├── PermissionChecker.java                  // Bean "permissionChecker": has/hasAny/hasAll, ROLE_ADMIN pass toàn bộ quyền
│   │   ├── PermissionResolver.java                 // Interface phân giải permissions từ tập role
│   │   ├── RequiresAllPermission.java              // Meta-annotation AND nhiều quyền
│   │   ├── RequiresAnyPermission.java              // Meta-annotation OR nhiều quyền
│   │   ├── RequiresPermission.java                 // Meta-annotation 1 quyền (@PreAuthorize + template {value})
│   │   ├── RestSecurityExceptionHandler.java       // Bắt 401/403 (và AccountStatusException -> 403) ở tầng Filter
│   │   ├── RolePermissionCache.java                // Cache role->permissions bằng AtomicReference (@PostConstruct + @Scheduled 5p + lazy throttle 10s)
│   │   └── UserAccessLoader.java                   // Interface cầu nối để common lấy roles và bảng role->permissions từ module nghiệp vụ
│   ├── service/
│   │   ├── IdempotencyService.java                 // Contract xử lý vòng đời khóa idempotency
│   │   └── impl/
│   │       └── IdempotencyServiceImpl.java         // TransactionTemplate(REQUIRES_NEW): saveProcessing, handleExisting, markCompleted, deleteErrorRecord
│   └── util/
│       ├── SecurityUtil.java                       // Đọc JWT, username, keycloakId, actor, roles, permissions, HttpServletRequest
│       └── StringUtil.java                         // normalizeVi, stripInvisible, equalsViIgnoreCaseNoAccent, formatFileNameWithTime, tosha256
│
└── feature/                                        // Khung giữ chỗ cho 1 module nghiệp vụ (nhân bản theo tên module thực tế)
    ├── package-info.java                           // @ApplicationModule
    ├── config/package-info.java
    ├── constant/package-info.java
    ├── controller/ (+ api/)
    ├── entity/
    ├── mapper/
    ├── model/ (+ dto/, request/, response/)
    ├── repository/ (+ custom/impl/)
    └── service/ (+ contract/, impl/)
```

---

## 2. Vòng đời ứng dụng

### 2.1 Khởi động (`Startup`)

```text
Application.main()
  1. TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))  // đồng bộ giờ JVM, Hibernate và JDBC
  2. SpringApplication.run(Application.class, args)
  3. Đọc application.yaml + application-<profile>.yaml
  4. Quét component từ com.duync.template -> tạo bean, bind @ConfigurationProperties, bật JPA Auditing, Caching, Scheduling
  5. RolePermissionCache.@PostConstruct -> gọi UserAccessLoader.getAllRolePermissions() nạp cache vào AtomicReference
  6. Hibernate validate schema DB (ddl-auto: validate)
  7. Tomcat + Virtual Threads sẵn sàng phục vụ tại port ${SERVER_PORT:8080}
```

### 2.2 Vòng đời 1 HTTP Request

```text
[1] HTTP Request (+ Authorization: Bearer <JWT>, tùy chọn X-Request-Id, Idempotency-Key)
      │
[2] Spring Security Filter Chain (TRƯỚC DispatcherServlet):
      ├─ BearerTokenAuthenticationFilter + NimbusJwtDecoder (verify chữ ký offline qua jwk-set-uri)
      ├─ KeycloakJwtAuthenticationConverter -> UserAccessLoader + RolePermissionCache -> SecurityContext
      └─ Lỗi tại đây -> RestSecurityExceptionHandler (401 hoặc 403)
      │
[3] MdcLoggingFilter (OncePerRequestFilter):
      └─ Bơm traceId (X-Request-Id hoặc UUID) + username vào MDC, gắn header X-Request-Id trả về
      │
[4] DispatcherServlet -> map URL (đã gắn tiền tố từ AppModule qua ModuleUrlPrefixConfig) -> Controller
      │
[5] Chuỗi AOP Proxy quanh Controller method:
      ├─ LogExecutionAspect (@Order(1)): ghi [REQUEST] + actor + body (đã mask & cắt ngắn)
      ├─ IdempotencyAspect  (@Order(2)): nếu có @Idempotent -> xin khóa REQUIRES_NEW / phát lại response cũ
      └─ MethodSecurity     (@RequiresPermission): gọi bean @permissionChecker kiểm tra quyền từ SecurityContext
      │
[6] Controller -> Service (@Transactional) -> Repository -> MySQL
      │
[7] LogExecutionAspect ghi [RESPONSE] (hoặc WARN [RESPONSE-ERROR] khi ném exception)
      │
[8] Jackson 3 serialize ApiResponse<T> -> JSON -> Client
      │
[9] finally của MdcLoggingFilter: ghi [API] METHOD URI -> STATUS (ms) và MDC.clear()
```

### 2.3 Vòng đời Exception (2 tầng tách biệt)

| Loại lỗi | Nơi phát sinh / Bị chặn | Thành phần xử lý | HTTP Status mặc định |
| :--- | :--- | :--- | :--- |
| Thiếu / sai / hết hạn JWT | Security Filter Chain | `RestSecurityExceptionHandler.commence` | `401` (`CommonMessage.UNAUTHORIZED`) |
| Tài khoản khóa / vô hiệu (`LockedException`, `DisabledException`) | `UserAccessLoaderImpl` (trong Filter) | `RestSecurityExceptionHandler.commence` | `403` (`ACCOUNT_LOCKED` / `DISABLED` / `BLOCKED`) |
| Không đủ quyền ở URL matcher | Security Filter Chain | `RestSecurityExceptionHandler.handle` | `403` (`CommonMessage.FORBIDDEN`) |
| Không đủ quyền ở `@RequiresPermission` | AOP Method Security (MVC) | `GlobalExceptionHandler.handleAccessDenied` | `403` (`CommonMessage.FORBIDDEN`) |
| Lỗi nghiệp vụ (`BusinessException`, `ResourceNotFoundException`) | Service / AOP (`BaseException`) | `GlobalExceptionHandler.handleBusiness` | Theo `e.getStatus()` (`400`/`404`/`409`/`422`...) |
| Lỗi `@Valid` / `BindException` | MVC Data Binding | `GlobalExceptionHandler.handleValidation` | `400` + map `fieldErrors` |
| Xung đột `@Version` (`ObjectOptimisticLockingFailureException`) hoặc ràng buộc DB (`DataIntegrityViolationException`) | JPA / MySQL | `GlobalExceptionHandler` | `409` (`CONFLICT`) |
| 404/405/415 MVC (`ErrorResponse`) hoặc lỗi không lường trước | DispatcherServlet / Bất kỳ | `GlobalExceptionHandler.handleAll` | Giữ `4xx` hoặc trả `500` |

---

## 3. Xác thực & Phân quyền (Keycloak Hybrid + DB RBAC)

### 3.1 Kiến trúc Hybrid

- **Keycloak** chỉ làm nhiệm vụ xác thực (AuthN): quản lý đăng nhập, phát JWT ký bằng private key, publish public key tại `spring.security.oauth2.resourceserver.jwt.jwk-set-uri`. Backend verify token **offline** bằng JWKS cache (stateless, không gọi Keycloak ở mỗi request).
- **Database ứng dụng** làm chủ phần phân quyền (AuthZ): lưu user (`keycloak_id`, `username`), vai trò, menu, mã quyền, quan hệ vai trò–quyền.
- **Cầu nối `UserAccessLoader`:**
  - `getRolesByKeycloakId(sub, preferredUsername)`: trả tập mã role đang hoạt động của user (truyền thêm `preferredUsername` để xử lý trường hợp user seed sẵn chưa lưu `keycloak_id` ở lần đăng nhập đầu).
  - `getAllRolePermissions()`: trả `Map<roleCode, Set<permissionCode>>` cho `RolePermissionCache`.

### 3.2 Chiến lược cache quyền (`RolePermissionCache`)

1. **Startup (`@PostConstruct`):** nạp toàn bộ `role -> permissions` vào `AtomicReference<Map<String, Set<String>>>` (swap nguyên khối, không khóa đọc).
2. **Định kỳ (`@Scheduled`):** làm mới mỗi `${app.admin.refresh-ms:300000}` ms (mặc định 5 phút). Nếu nguồn trả rỗng khi lỗi, **giữ nguyên cache cũ** để tránh làm toàn bộ user bị 403.
3. **Lazy reload khi gặp role lạ:** nếu user có role chưa nằm trong cache, tự reload lại ngay nhưng bị throttle bởi `LAZY_MIN_INTERVAL_MS = 10_000` (10 giây) dùng `AtomicLong.compareAndSet` để tránh gọi DB dồn dập.
4. **Refresh chủ động:** khi màn quản trị cập nhật phân quyền cho role, Service nghiệp vụ gọi thẳng `rolePermissionCache.refreshCache()`.

### 3.3 Kiểm tra quyền ở tầng Method & Bypass `ADMIN`

- `@RequiresPermission("...")` dịch `{value}` thành `@permissionChecker.has('...')` nhờ bean **`static AnnotationTemplateExpressionDefaults`** trong `SecurityConfig`. *(Thiếu bean này thì `{value}` bị hiểu theo nghĩa đen và luôn trả 403).*
- `PermissionChecker` kiểm tra `isAdmin()` (`SecurityUtil.hasRole("ADMIN")`) trước: nếu user mang role `ADMIN` thì pass toàn bộ kiểm tra quyền ở BE.
- **Debug khi gặp 403 lạ:** kiểm tra theo thứ tự: (1) JWT đã qua `RestSecurityExceptionHandler` chưa hay bị `AccountStatusException` → (2) `KeycloakJwtAuthenticationConverter.convert()` đã nạp đúng `ROLE_*` và permission chưa → (3) `PermissionChecker.has()` có nhận đủ quyền trong `SecurityUtil.getPermissions()` chưa.

---

## 4. Cơ chế AOP dùng chung (`@LogExecution` & `@Idempotent`)

### 4.1 `@LogExecution` & `LogExecutionAspect` (`@Order(1)`)

- Tự động chặn toàn bộ class trong `within(com.duync.template..controller..*)`, các class gắn `@LogExecution` (`@within`), và các method gắn `@LogExecution` (`@annotation`).
- Đứng tên Logger của **class đích bị chặn** (`LoggerFactory.getLogger(method.getDeclaringClass())`).
- Lấy `HttpServletRequest` qua `SecurityUtil.getHttpRequest().filter(r -> r.getMethod() != null && !r.getMethod().isBlank())` (loại bỏ `MockHttpServletRequest` rỗng khi chạy `@SpringBootTest` cho service nội bộ).
- Tự động che `***` cho tham số/thuộc tính JSON có tên chứa `password`, `secret`, `token`, `credential` (`CommonConst.LOG_SENSITIVE_KEYS`), bỏ qua object Servlet (`HttpServletRequest`, `HttpServletResponse`, `BindingResult`), tóm tắt nhị phân (`MultipartFile`, `Resource`, `InputStream`, `byte[]`), và cắt chuỗi theo `app.log.max-payload-length`.
- Mọi lỗi khi serialize log đều được bắt lại (trả `[ClassName]`) — không bao giờ làm hỏng luồng nghiệp vụ.

### 4.2 `@Idempotent` & `IdempotencyAspect` (`@Order(2)`)

- Chạy vòng trong sau `LogExecutionAspect` nên request bị replay hay bị chặn `409`/`422` vẫn ghi đủ log `[REQUEST]` / `[RESPONSE]`.
- Phạm vi chống trùng gồm 4 cột: `(actor, http_method, request_path, idempotency_key)`, payload được chuẩn hóa (xử lý an toàn `MultipartFile`, bỏ qua arg servlet) rồi băm SHA-256 (`StringUtil.tosha256`).
- Luồng xử lý DB trong `IdempotencyServiceImpl` dùng **`TransactionTemplate` với `PROPAGATION_REQUIRES_NEW`** (tách rời transaction nghiệp vụ):
  1. `INSERT` thẳng trạng thái `PROCESSING` → thành công thì chạy nghiệp vụ, xong ghi `COMPLETED` + `http_status` + `response_body` (`markCompleted`); nếu nghiệp vụ ném lỗi thì xóa bản ghi khóa (`deleteErrorRecord`) để client gọi lại được ngay.
  2. Nếu đụng `DataIntegrityViolationException` → mở `REQUIRES_NEW`, `SELECT ... FOR UPDATE` (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) và xử lý trong `handleExisting`: hết TTL → chiếm lại khóa; khác `requestHash` → ném `422`; đang `PROCESSING` còn lock → ném `409`, hết lock → chiếm lại khóa; đã `COMPLETED` → phát lại (`replayResponse`) đúng kiểu generic ban đầu của Controller qua `objectMapper.constructType(method.getGenericReturnType())`.
- `IdempotencyCleanupJob` chạy mỗi 3h sáng (`app.idempotency.cleanup-cron`) xóa cứng các bản ghi quá hạn `expires_at`.

**DDL MySQL chuẩn cho bảng `sys_idempotency_keys`:**

```sql
CREATE TABLE IF NOT EXISTS sys_idempotency_keys (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    idempotency_key  VARCHAR(100) NOT NULL,
    actor            VARCHAR(100) NOT NULL,
    http_method      VARCHAR(10)  NOT NULL,
    request_path     VARCHAR(255) NOT NULL,
    request_hash     VARCHAR(64)  NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    http_status      INT          NULL,
    response_body    MEDIUMTEXT   NULL,
    locked_until     DATETIME(6)  NOT NULL,
    expires_at       DATETIME(6)  NOT NULL,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_idempotency_scope UNIQUE (actor, http_method, request_path, idempotency_key),
    INDEX idx_idempotency_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

---

## 5. Build & Run

- **Yêu cầu:** JDK 21, Maven Wrapper (`mvnw` / `mvnw.cmd`), MySQL 8, Keycloak (hoặc tắt security khi test local bằng `APP_SECURITY_ENABLED=false`).

```powershell
# Kiểm tra biên dịch
.\mvnw.cmd test-compile

# Chạy ứng dụng local
.\mvnw.cmd spring-boot:run
```

- Tài liệu Swagger UI (có nút **Authorize BearerAuth**): `/swagger-ui.html`.

---

## 6. Checklist clone tạo service mới

Xem chi tiết từng bước khởi tạo tại [../AGENTS.md](../AGENTS.md) mục 2:
1. Đổi `artifactId` trong `pom.xml`, đổi package `com.duync.template` (nhớ cả `AppModule.java` và `LogExecutionAspect.java`).
2. Cập nhật `application.yaml` (tên service, DB, Keycloak, CORS).
3. Tạo bean `@Service implements UserAccessLoader`.
4. Tạo bảng `sys_idempotency_keys` (và các bảng nghiệp vụ) trong MySQL.
5. Nhân bản `feature/` theo tên module nghiệp vụ, đăng ký trong `AppModule`, và xóa `feature/` mẫu khi không còn dùng.
