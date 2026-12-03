package com.duync.smart_wms_service.common.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

// Cấu hình danh sách origin FE được phép gọi API từ trình duyệt (Angular local / domain deploy)
@Data
@Validated
@Component
@ConfigurationProperties(prefix = "app.cors")
public class CorsProperties {

    // Origin đầy đủ scheme + host + port (vd http://localhost:4200), không dùng "*" khi allowCredentials=true.
    // Biến môi trường APP_CORS_ALLOWED_ORIGINS có thể ghi đè bằng chuỗi phân tách dấu phẩy.
    @NotEmpty
    private List<@NotBlank String> allowedOrigins;
}
