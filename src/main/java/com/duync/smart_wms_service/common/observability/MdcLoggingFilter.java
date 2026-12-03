package com.duync.smart_wms_service.common.observability;

import java.io.IOException;
import java.util.UUID;

import org.jspecify.annotations.NonNull;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.duync.smart_wms_service.common.constant.CommonConst;
import com.duync.smart_wms_service.common.util.SecurityUtil;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

// Bơm traceId (X-Request-Id) và username vào MDC cho mọi dòng log trong request, đồng thời log tóm tắt API
@Slf4j
@Component
public class MdcLoggingFilter extends OncePerRequestFilter {

    // Chạy sau filter xác thực để đọc được username từ SecurityContext; đặt MDC trước khi vào controller
    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        long startNanos = System.nanoTime();
        String traceId = resolveTraceId(request);

        try {
            MDC.put(CommonConst.TRACE_ID_KEY, traceId);
            MDC.put(CommonConst.MDC_USERNAME_KEY, SecurityUtil.getCurrentUsername());
            // Trả về header để FE / Postman đối chiếu traceId khi cần tra log
            response.setHeader(CommonConst.HEADER_REQUEST_ID, traceId);

            filterChain.doFilter(request, response);
        } finally {
            String uri = request.getRequestURI();
            if (!uri.startsWith("/actuator")) {
                long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
                log.info("[API] {} {} -> {} ({}ms)", request.getMethod(), uri, response.getStatus(), durationMs);
            }
            // Xóa MDC để thread tái dùng không rò traceId / username sang request sau
            MDC.clear();
        }
    }

    // Ưu tiên X-Request-Id hợp lệ từ client/gateway; thiếu hoặc chứa ký tự lạ thì tự sinh UUID
    private String resolveTraceId(HttpServletRequest request) {
        String requestId = request.getHeader(CommonConst.HEADER_REQUEST_ID);
        if (requestId != null && CommonConst.REQUEST_ID_PATTERN.matcher(requestId).matches()) {
            return requestId;
        }
        return UUID.randomUUID().toString();
    }
}
