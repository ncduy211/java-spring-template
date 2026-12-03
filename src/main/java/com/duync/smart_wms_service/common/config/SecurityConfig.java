package com.duync.smart_wms_service.common.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.duync.smart_wms_service.common.security.KeycloakJwtAuthenticationConverter;
import com.duync.smart_wms_service.common.security.RestSecurityExceptionHandler;

import lombok.RequiredArgsConstructor;

/**
 * Cấu hình bảo mật tầng HTTP Filter + bật Method Security (@RequiresPermission
 * / @PreAuthorize).
 *
 * Tư duy 4 lớp từ trên xuống dưới (không cần học thuộc tên hàm, hiểu đúng thứ
 * tự là tự viết lại được):
 * 1. Chuẩn bị bean & hằng số URL public (Swagger, Actuator, API public).
 * 2. Cấu hình SecurityFilterChain:
 * a) Tắt CSRF, bật CORS, set Session STATELESS.
 * b) Nếu tắt security (app.security.enabled=false) -> permitAll() hết để test
 * nhanh.
 * c) Phân quyền theo URL (PUBLIC_ENDPOINTS -> permitAll, còn lại ->
 * authenticated).
 * d) Gắn OAuth2 Resource Server (verify JWT + converter + handler 401/403).
 * e) Gắn exceptionHandling dự phòng cho lỗi ngoài Resource Server (cũng
 * 401/403).
 * 3. Bean CorsConfigurationSource (đọc origin từ CorsProperties).
 * 4. Bean static AnnotationTemplateExpressionDefaults (để {value}
 * trong @RequiresPermission chạy được).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final KeycloakJwtAuthenticationConverter keycloakJwtAuthenticationConverter;
    private final RestSecurityExceptionHandler restSecurityExceptionHandler;
    private final CorsProperties corsProperties;

    @Value("${app.security.enabled:true}")
    private boolean securityEnabled;

    private static final String[] PUBLIC_ENDPOINTS = {
            "/actuator/health/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/*/api/public/test/**",
            "/*/api/v1/public/**",
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Tắt CSRF: REST stateless dùng Bearer token (không cookie) -> CSRF không áp
                // dụng.
                .csrf(AbstractHttpConfigurer::disable)
                // Bật CORS: Spring Security tự tìm bean CorsConfigurationSource (theo type) bên
                // dưới.
                .cors(Customizer.withDefaults())
                // Không tạo/dùng HTTP session: mỗi request tự mang token -> stateless, scale
                // ngang dễ.
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // Nếu tắt filter thì cho qua hết
        if (!securityEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(auth -> auth
                // Chỉ bỏ filter cho các PUBLIC_ENDPOINTS
                .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        // Gọi keycloakJwtAuthenticationConverter nạp role và permission vào authority
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtAuthenticationConverter))
                        // Bắt 401/403 ở tầng filter cũng trả về ApiResponse
                        .authenticationEntryPoint(restSecurityExceptionHandler)
                        .accessDeniedHandler(restSecurityExceptionHandler))
                // Bắt cả lỗi auth không thuộc resource server
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(restSecurityExceptionHandler)
                        .accessDeniedHandler(restSecurityExceptionHandler));

        return http.build();
    }

    // Khai báo CORS: origin/method/header nào được phép gọi cross-origin.
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // Danh sách origin đọc từ app.cors.allowed-origins để đổi môi trường không phải
        // build lại.
        configuration.setAllowedOrigins(corsProperties.getAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    // Bật {value} cho @RequiresPermission("...")
    @Bean
    static AnnotationTemplateExpressionDefaults annotationTemplateExpressionDefaults() {
        return new AnnotationTemplateExpressionDefaults();
    }

}
