package com.duync.smart_wms_service.common.config;

import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import com.duync.smart_wms_service.common.constant.CommonConst;
import com.duync.smart_wms_service.common.util.SecurityUtil;

// Bật JPA Auditing để BaseEntity tự động điền createdBy, createdAt, updatedBy, updatedAt
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class JpaAuditingConfig {

    // Luồng không có JWT (job nền / startup) ghi "system" để phân biệt với request
    // người dùng
    @Bean
    public AuditorAware<String> auditorAware() {
        return () -> Optional.of(
                SecurityUtil.getJwt().isPresent()
                        ? SecurityUtil.getCurrentUsername()
                        : CommonConst.SYSTEM_USER);
    }
}
