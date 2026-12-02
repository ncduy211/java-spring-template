package com.duync.smart_wms_service.common.security;

import org.springframework.stereotype.Component;

import com.duync.smart_wms_service.common.util.SecurityUtil;

import java.util.Set;

// Kiểm tra quyền action-level. Dùng: @PreAuthorize("@permissionChecker.has('application:create')")
@Component("permissionChecker")
public class PermissionChecker {

    // Cần đúng 1 permission cụ thể
    public boolean has(String permissionCode) {
        return SecurityUtil.getPermissions().contains(permissionCode);
    }

    // Cần ít nhất 1 trong các permission truyền vào
    public boolean hasAny(String... codes) {
        Set<String> permissions = SecurityUtil.getPermissions();
        for (String code : codes) {
            if (permissions.contains(code)) {
                return true;
            }
        }
        return false;
    }

    // Cần tất cả permission truyền vào
    public boolean hasAll(String... codes) {
        Set<String> permissions = SecurityUtil.getPermissions();
        for (String code : codes) {
            if (!permissions.contains(code)) {
                return false;
            }
        }
        return true;
    }
}
