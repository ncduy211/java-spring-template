# AGENTS — Java Spring Template (`java-spring-template`)

> Tài liệu hướng dẫn bắt buộc cho **AI Agent và lập trình viên** trước khi dùng template này để dựng dự án mới hoặc chỉnh sửa mã nguồn.

## 1. Tài liệu phải đọc trước khi code

1. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Cấu trúc thư mục, vòng đời ứng dụng/request/exception, luồng Keycloak Hybrid + RBAC, cơ chế `@LogExecution` + `@Idempotent`, build/run và checklist clone.
2. [docs/CONVENTION.md](docs/CONVENTION.md) — Quy ước đặt tên, phân tầng, `ApiResponse`, exception, phân quyền, `@Idempotent`/`@LogExecution`, JPA/DB-first, logging và quy tắc Git commit.

---

## 2. Lưu ý BẮT BUỘC trước khi sử dụng (khi clone tạo service mới)

Template hiện chỉ giữ hạ tầng `common/` và khung giữ chỗ `feature/` (chưa có bean cài đặt nghiệp vụ), nên khi clone ra dự án mới bắt buộc làm đủ các bước sau trước khi chạy:

1. **Cài đặt bean `UserAccessLoader`:**
   - `KeycloakJwtAuthenticationConverter` và `RolePermissionCache` phụ thuộc interface `common.security.UserAccessLoader`.
   - Nếu trong dự án chưa có `@Service` nào `implements UserAccessLoader`, Spring Boot sẽ **lỗi không khởi động được** (`NoSuchBeanDefinitionException`).
2. **Đổi định danh dự án & package gốc (`com.duync.template`):**
   - Sửa `artifactId` trong `pom.xml`.
   - Đổi `com.duync.template` → `com.duync.<service_moi>` trên toàn bộ class và cập nhật **2 chỗ dùng chuỗi tên package** dễ bị sót:
     - `AppModule.getBasePackage()` trong `common/module/AppModule.java`.
     - Biểu thức `@Around(...)` trong `common/aop/log_execution/LogExecutionAspect.java` (`@annotation`, `@within` và `within(com.duync.<service_moi>..controller..*)`).
3. **Cập nhật `src/main/resources/application.yaml`:**
   - Đổi `APP_NAME`, `DB_URL` (`app_db` → DB dự án mới), `KEYCLOAK_JWK_SET_URI`, `KEYCLOAK_REALM`, `KEYCLOAK_ADMIN_CLIENT_ID`, và `APP_CORS_ALLOWED_ORIGINS` (lưu ý `CorsProperties` gắn `@NotEmpty`, không được để danh sách origin rỗng).
   - Khi test local chưa có Keycloak, tạm đặt `APP_SECURITY_ENABLED=false` (mặc định `true`).
4. **Đăng ký phân hệ mới trong `common/module/AppModule.java`:**
   - Mỗi module nghiệp vụ mới khai báo 1 hằng trong enum `AppModule` (vd `IDENTITY("IDENTITY", "identity")`) để `ModuleUrlPrefixConfig` tự gắn tiền tố URL `/<packageName>` cho mọi Controller trong gói đó.
5. **Chuẩn bị bảng kỹ thuật `sys_idempotency_keys` trong DB (DB-first):**
   - `application.yaml` mặc định `spring.jpa.hibernate.ddl-auto: validate` và `src/main/resources/db/migration/` đang giữ trống (`.gitkeep`).
   - Phải tạo bảng `sys_idempotency_keys` trong MySQL trước khi boot app (xem câu lệnh SQL chuẩn trong [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) mục 4.2).
   - **Cảnh báo:** Chỉ tạo unique constraint 4 cột `uk_idempotency_scope (actor, http_method, request_path, idempotency_key)`, **tuyệt đối không** đánh unique riêng lên cột `idempotency_key` (kẻo khác user hoặc khác API dùng trùng key sẽ dính lỗi 409).

---

## 3. Quy tắc sống còn khi code

- **Ranh giới gói (`common` vs module nghiệp vụ):**
  - `common/` **không bao giờ import** bất kỳ class nào từ `feature/` hay module nghiệp vụ (ngoại lệ duy nhất là `common/security/` gọi gián tiếp qua interface `UserAccessLoader`).
  - Giao tiếp giữa các module nghiệp vụ trong cùng monolith chỉ gọi qua Java interface trong `<module>.service.contract` (`@NamedInterface("contract")`), không gọi thẳng `Repository` hay `Controller` của module khác.
- **Spring Boot 4 & Jackson 3:**
  - `ObjectMapper`, `JavaType`, `JsonNode`, `SimpleModule` thuộc package **`tools.jackson.databind.*`** — không import nhầm `com.fasterxml.jackson.databind.*`.
  - Riêng annotation như `@JsonFormat`, `@JsonInclude` vẫn giữ `com.fasterxml.jackson.annotation.*`.
- **Phân biệt lỗi Security tầng Filter vs tầng Controller:**
  - Trong class `implements UserAccessLoader`, nếu tài khoản bị khóa/vô hiệu hóa **bắt buộc ném `LockedException` hoặc `DisabledException` (`AccountStatusException`)** của Spring Security để `RestSecurityExceptionHandler` trả HTTP `403` đúng thông báo. **Không** ném `BusinessException` tại đây (Filter không qua `GlobalExceptionHandler`, sẽ văng lỗi 500).
- **Thứ tự Proxy AOP (`@Order`):**
  - `LogExecutionAspect` (`@Order(1)`) luôn bọc ngoài `IdempotencyAspect` (`@Order(2)`). Nếu thêm Aspect mới bọc quanh Controller, chú ý `@Order` để không che mất log hoặc phá vỡ transaction của `IdempotencyServiceImpl`.
- **JPA / DB-first:**
  - Không dùng `@OneToMany` / `@ManyToMany`; bảng trung gian tách thành Entity riêng; quan hệ giữa các module chỉ lưu ID logic (`Long`).
  - Entity nghiệp vụ kế thừa `BaseEntity` (xóa mềm bằng `CommonConst.NOT_DELETED = 0` / `CommonConst.DELETED = 1`); riêng bảng kỹ thuật xóa cứng như `IdempotencyKey` không kế thừa `BaseEntity`.
- **Kiểm tra & Commit:**
  - Sau mọi thay đổi code Java, chạy `.\mvnw.cmd test-compile` (hoặc `.\mvnw.cmd test`) xác nhận `BUILD SUCCESS` trước khi báo xong.
  - Tuân thủ quy ước commit ở [docs/CONVENTION.md](docs/CONVENTION.md) mục 10 (`feat(<scope>)`, `fix(<scope>)`, `test(<scope>)`; hỏi xác nhận trước khi dùng `refactor`, `docs`, `chore`, `build`).
