package com.duync.template.common.security;

import org.springframework.stereotype.Component;

import com.duync.template.common.constant.CommonConst;
import com.duync.template.common.util.SecurityUtil;

import java.util.Set;

// Kiểm tra quyền action-level. Dùng: @PreAuthorize("@permissionChecker.has('application:create')")
@Component("permissionChecker")
public class PermissionChecker {

    // Cần đúng 1 permission cụ thể
    public boolean has(String permissionCode) {
        if (isAdmin()) {
            return true;
        }

        return SecurityUtil.getPermissions().contains(permissionCode);
    }

    // Cần ít nhất 1 trong các permission truyền vào
    public boolean hasAny(String... codes) {
        if (isAdmin()) {
            return true;
        }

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
        if (isAdmin()) {
            return true;
        }

        Set<String> permissions = SecurityUtil.getPermissions();
        for (String code : codes) {
            if (!permissions.contains(code)) {
                return false;
            }
        }
        return true;
    }

    // Nếu là role ADMIN thì pass tất cả quyền, không cần check
    private boolean isAdmin() {
        return SecurityUtil.hasRole(CommonConst.ROLE_ADMIN);
    }
}
