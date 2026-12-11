package com.duync.template.common.aop.log_execution;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Đánh dấu method hoặc class (VD: service/job không phải Controller) cần tự động log [REQUEST] / [RESPONSE] + thời gian
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface LogExecution {

    // true: log cả response body (mặc định); false: chỉ log [REQUEST] và thời gian, bỏ qua body response (dùng khi response quá nhạy cảm)
    boolean logResponse() default true;
}
