package com.duync.template.common.aop.idempotency;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Annotation đánh dấu những API cần cơ chế idempotency để tránh thao tác 2 lần trùng nhau
// Thường dùng cho POST (những API cần INSERT vào db)
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    // Thời gian lưu kết quả COMPLETED (mặc định 24 giờ) để phát lại khi mạng retry
    int ttlSeconds() default 86400;

    // Thời gian tối đa giữ trạng thái PROCESSING (mặc định 30 giây) tránh kẹt vĩnh viễn nếu server sập
    int lockSeconds() default 30;

    // true: bắt buộc FE gửi header Idempotency-Key; false: thiếu header thì cho chạy bình thường
    boolean required() default true;
}
