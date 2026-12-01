package com.duync.smart_wms_service.common.exception;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public abstract class BaseException extends RuntimeException {
    HttpStatus status;
    Map<String, Object> fieldErrors;

    protected BaseException(HttpStatus status, String message) {
        this(status, message, null);
    }

    protected BaseException(HttpStatus status, String message, Map<String, String> fieldErrors) {
        super(message);
        this.status = status;
        this.fieldErrors = (fieldErrors == null || fieldErrors.isEmpty())
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(fieldErrors));
    }
}
