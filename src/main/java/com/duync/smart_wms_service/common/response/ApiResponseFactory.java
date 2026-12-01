package com.duync.smart_wms_service.common.response;

import java.time.LocalDateTime;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

// Tạo ApiResponse chuẩn từ mã phản hồi
@Component
public class ApiResponseFactory {

    private <T> ApiResponse<T> of(HttpStatus status, T data, String message) {
        return ApiResponse.<T>builder()
                .transactionTime(LocalDateTime.now())
                .code(status.name())
                .message(message)
                .traceId(MDC.get("traceId"))
                .data(data)
                .build();
    }

    // Tạo ApiResponse thành công không kèm dữ liệu
    public ApiResponse<Void> success(String message) {
        return this.of(HttpStatus.OK, null, message);
    }

    // Tạo ApiResponse thành công kèm dữ liệu
    public <T> ApiResponse<T> success(T data, String message) {
        return this.of(HttpStatus.OK, data, message);
    }

    // Tạo ApiResponse lỗi theo mã không kèm các tham số
    public ApiResponse<Void> error(HttpStatus status, String message) {
        return this.of(status, null, message);
    }

    // Tạo ApiResponse lỗi theo mã kèm các tham số
    public <T> ApiResponse<T> error(HttpStatus status, T data, String message) {
        return this.of(status, data, message);
    }
}
