package com.duync.template.common.constant;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

// Các hằng số kỹ thuật dùng chung toàn hệ thống (tách riêng khỏi CommonMessage)
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CommonConst {
    // Tên file mặc định nếu tên file trống
    public static final String DEFAULT_FILE_NAME = "file_";

    // Audit & Xóa mềm (khớp BaseEntity)
    public static final int NOT_DELETED = 0;
    public static final int DELETED = 1;
    public static final String SYSTEM_USER = "system";
    public static final String ANONYMOUS_USER = "anonymous";

    // Trace & Định dạng thời gian
    public static final String TRACE_ID_KEY = "traceId";
    public static final String MDC_USERNAME_KEY = "username";
    public static final String HEADER_REQUEST_ID = "X-Request-Id";
    public static final Pattern REQUEST_ID_PATTERN = Pattern.compile("^[A-Za-z0-9-]{1,64}$");
    public static final String TIMEZONE = "Asia/Ho_Chi_Minh";
    public static final String DATE_TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";
    public static final DateTimeFormatter FILE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    // Keycloak JWT Claims & Tiền tố phân quyền
    public static final String CLAIM_PREFERRED_USERNAME = "preferred_username";
    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_NAME = "name";
    public static final String CLAIM_CLIENT_ID = "azp";
    public static final String ROLE_PREFIX = "ROLE_";
    public static final String PERMISSION_DELIMITER = ":";
    public static final String ROLE_ADMIN = "ADMIN";

    // Idempotency & Mã hóa
    public static final String HEADER_IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final int IDEMPOTENCY_KEY_MAX_LENGTH = 100;
    public static final String HASH_ALGORITHM_SHA256 = "SHA-256";

    // Log Execution
    public static final String LOG_SENSITIVE_MASK = "***";
    public static final List<String> LOG_SENSITIVE_KEYS = List.of("password", "secret", "token", "credential");

    public static final Locale VI_LOCALE = Locale.forLanguageTag("vi-VN");
}
