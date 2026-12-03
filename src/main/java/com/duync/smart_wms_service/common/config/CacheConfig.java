package com.duync.smart_wms_service.common.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

// Kích hoạt Spring Cache (@Cacheable / @CacheEvict) dùng Caffeine đã cấu hình trong application.yaml
@Configuration
@EnableCaching
public class CacheConfig {
}
