package com.duync.smart_wms_service.common.module;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

@Getter
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum WmsModule {

    IDENTITY("IDENTITY", "identity"),
    CATALOG("CATALOG", "catalog"),
    INVENTORY("INVENTORY", "inventory"),
    ORDER("ORDER", "order");

    // Mã ghi vào db
    String code;
    // Tiền tố url
    String packageName;

    // Tiền tố URL của mọi controller trong gói phân hệ, vd /vehicle.
    public String getUrlPrefix() {
        return "/" + packageName;
    }

    // Gói Java gốc của phân hệ
    public String getBasePackage() {
        return "com.duync.smart_wms_service." + packageName;
    }
}
