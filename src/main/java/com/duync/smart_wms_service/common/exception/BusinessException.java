package com.duync.smart_wms_service.common.exception;

import java.util.Map;

import org.springframework.http.HttpStatus;

import com.duync.smart_wms_service.common.constant.CommonMessage;

public class BusinessException extends BaseException {

    public BusinessException(HttpStatus status, String message) {
        super(status, message);
    }

    public BusinessException(HttpStatus status, String message, Map<String, String> fieldErrors) {
        super(status, message, fieldErrors);
    }

    // Lỗi form lớn, suy luôn câu toast từ field lỗi
    public static BusinessException ofFieldErrors(HttpStatus status, Map<String, String> fieldErrors) {
        String message = (fieldErrors == null || fieldErrors.isEmpty())
                ? CommonMessage.VALIDATION_ERROR
                : CommonMessage.VALIDATION_ERROR + ": " + String.join(", ", fieldErrors.keySet());

        return new BusinessException(status, message, fieldErrors);
    }
}
