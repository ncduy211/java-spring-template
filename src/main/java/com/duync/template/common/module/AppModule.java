package com.duync.template.common.module;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

// Khai báo các phân hệ nghiệp vụ để tự gắn tiền tố URL (vd: IDENTITY("IDENTITY", "identity") -> /identity/...)
@Getter
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum AppModule {
    ;

    // Mã ghi vào DB / phân quyền
    String code;
    // Tên package con và tiền tố URL
    String packageName;

    // Tiền tố URL của mọi controller trong gói phân hệ, vd /identity
    public String getUrlPrefix() {
        return "/" + packageName;
    }

    // Gói Java gốc của phân hệ
    public String getBasePackage() {
        return "com.duync.template." + packageName;
    }
}
