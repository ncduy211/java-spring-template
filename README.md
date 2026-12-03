# Java Common Starter

Template nền dùng chung cho các dự án **Java 21 + Spring Boot 4**, cung cấp sẵn tầng hạ tầng `common` đạt chuẩn thực tế (Security, Keycloak OAuth2 Resource Server, Cache phân quyền RBAC, Xử lý ngoại lệ tập trung, JPA Auditing, Chuẩn hóa dữ liệu Jackson, Trace Log với MDC, Chuẩn hóa Response API).

Thiết kế theo hướng **Modular Monolith** sạch sẽ ngay từ đầu và sẵn sàng mở rộng lên kiến trúc **Microservice**.

---

## Các tính năng cốt lõi (`common`)

- **Bảo mật & Phân quyền động RBAC (`common/security`, `common/config/SecurityConfig`)**
  - Xác thực Stateless theo chuẩn OAuth2 Resource Server với JWT từ Keycloak.
  - `KeycloakJwtAuthenticationConverter` tự động ánh xạ roles & permissions đã cache vào `GrantedAuthority`.
  - `RolePermissionCache` dùng `AtomicReference` kết hợp lịch nạp định kỳ (`@Scheduled`) và nạp bổ sung có giới hạn tần suất (throttled lazy reload).
  - Bộ annotation kiểm tra quyền ngắn gọn: `@RequiresPermission`, `@RequiresAnyPermission`, `@RequiresAllPermission`.
  - `RestSecurityExceptionHandler` xử lý lỗi 401/403 ngay tại tầng Filter, trả JSON đồng nhất theo `ApiResponse`.
  - Cấu hình CORS linh hoạt qua `CorsProperties` và công tắc bật/tắt bảo mật (`app.security.enabled`) phục vụ dev/test.
- **Chuẩn hóa Response & Xử lý lỗi tập trung (`common/response`, `common/exception`)**
  - Cấu trúc trả về thống nhất `ApiResponse<T>`, `PageResponse<T>` và `ApiResponseFactory` tự động gắn `traceId`.
  - Hệ thống exception kế thừa `BaseException` (`BusinessException`, `ResourceNotFoundException`) cùng `GlobalExceptionHandler` xử lý lỗi validation, optimistic locking, ràng buộc DB và fallback 4xx/5xx.
- **Tiện ích dùng chung (`common/util`, `common/constant`)**
  - `SecurityUtil`: đọc nhanh thông tin user hiện tại từ JWT/SecurityContext (`getCurrentUsername()`, `getKeycloakId()`, `getRoles()`, `getPermissions()`, `hasRole()`, `hasPermission()`).
  - `StringUtil`: bỏ dấu tiếng Việt & chuẩn hóa khoảng trắng (`normalizeVi`), cắt ký tự trắng/ẩn 2 đầu (`stripInvisible`), so sánh chuỗi tiếng Việt không phân biệt hoa thường/dấu (`equalsViIgnoreCaseNoAccent`), và làm sạch + gắn timestamp tên tệp tải về (`formatFileNameWithTime`).
  - `CommonConst` & `CommonMessage`: tách riêng hằng số kỹ thuật và thông báo hệ thống tiếng Việt.
- **Persistence & Auditing (`common/entity`, `common/config/JpaAuditingConfig`)**
  - Lớp `BaseEntity` dùng chung với cờ xóa mềm (`isDeleted`) và JPA Auditing tự động điền `createdBy`, `createdAt`, `updatedBy`, `updatedAt`.
- **Serialize JSON & Cache (`common/config/JacksonConfig`, `CacheConfig`)**
  - Tự động chuẩn hóa chuỗi đầu vào (Unicode NFC, loại bỏ ký tự trắng/ẩn 2 đầu, chuỗi rỗng chuyển thành `null`; giữ nguyên các trường `password`).
  - Khóa định dạng chuẩn cho `LocalDate` (`yyyy-MM-dd`) và `LocalDateTime` (`yyyy-MM-dd HH:mm:ss`).
  - Tích hợp Caffeine Cache với `@EnableCaching`.
- **Theo dõi & Ghi log (`common/observability/MdcLoggingFilter`)**
  - Đẩy `X-Request-Id` (`traceId`) và `username` vào SLF4J MDC xuyên suốt vòng đời request, ghi log tóm tắt API kèm thời gian xử lý.
- **Định tuyến theo Module & Tài liệu API (`common/module`, `common/config/OpenApiConfig`)**
  - Tự động gắn tiền tố URL cho Controller theo Enum phân hệ (`ModuleUrlPrefixConfig`).
  - Tích hợp sẵn SpringDoc OpenAPI (Swagger UI) có nút Authorize Bearer JWT.

---

## Công nghệ sử dụng

- **Ngôn ngữ & Framework:** Java 21, Spring Boot 4.0.x, Maven
- **Kiến trúc:** Spring Modulith (tách ranh giới module rõ ràng, sẵn sàng tách Microservice)
- **Bảo mật:** Spring Security, OAuth2 Resource Server (Keycloak JWT)
- **CSDL & Migration:** MySQL 8, Spring Data JPA, Flyway
- **Mapping & Cache:** MapStruct, Caffeine
- **Tiện ích & Tài liệu API:** Lombok, Apache POI, SpringDoc OpenAPI

---

## Lộ trình nâng cấp lên chuẩn Microservice

- [x] Hoàn thiện tầng `common` lõi (BaseEntity, Response, Exception, Security, Util, MDC, Jackson, Cache, Swagger)
- [ ] Bổ sung xác thực giao tiếp nội bộ giữa các service (`InternalClientAuthorization` & Client Credentials Token)
- [ ] Nâng cấp `RolePermissionCache` đồng bộ quyền từ xa qua `RestClient`
- [ ] Bổ sung bộ Engine Import/Export Excel dùng chung và Outbox/Job xử lý bất đồng bộ

---

## Hướng dẫn chạy nhanh

```bash
git clone https://github.com/ncduy211/java-common-starter.git
cd java-common-starter
./mvnw spring-boot:run
```

> Truy cập tài liệu API tại `/swagger-ui.html` sau khi ứng dụng khởi động.

---

## Quy ước nhánh Git

- `main`: Mã nguồn nền / các bản phát hành ổn định
- `develop`: Nhánh tích hợp chính
- `feature/*`, `fix/*`: Các nhánh phát triển tính năng và sửa lỗi
