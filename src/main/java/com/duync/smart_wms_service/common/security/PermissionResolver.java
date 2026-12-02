package com.duync.smart_wms_service.common.security;

import java.util.Collection;
import java.util.Set;

// Cho jwt convert gọi qua interface để mở rộng
// Đổi tập role -> tập permission
public interface PermissionResolver {

    // Gộp mã quyền của các vai trò người dùng đang có.
    Set<String> permissionsOf(Collection<String> roles);
}
