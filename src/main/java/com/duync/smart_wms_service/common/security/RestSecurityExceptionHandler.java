package com.duync.smart_wms_service.common.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import com.duync.smart_wms_service.common.response.ApiResponse;
import com.duync.smart_wms_service.common.response.ApiResponseFactory;
import com.duync.smart_wms_service.common.constant.CommonMessage;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Slf4j
@Component
@RequiredArgsConstructor
public class RestSecurityExceptionHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ApiResponseFactory responseFactory;
    private final ObjectMapper objectMapper;

    // 401 - thiếu / sai / hết hạn token (chưa xác thực được)
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        log.warn("Unauthorized: {} - {}", request.getRequestURI(), authException.getMessage());
        write(response, HttpStatus.UNAUTHORIZED, CommonMessage.UNAUTHORIZED);
    }

    // 403 - có token nhưng không đủ quyền (chặn ở tầng URL authorizeHttpRequests)
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        log.warn("Forbidden: {} - {}", request.getRequestURI(), accessDeniedException.getMessage());
        write(response, HttpStatus.FORBIDDEN, CommonMessage.FORBIDDEN);
    }

    // Tự ghi JSON vào response vì ở tầng filter chưa có bộ chuyển đổi thông điệp
    // của MVC.
    private void write(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        ApiResponse<?> body = responseFactory.error(status, message);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}