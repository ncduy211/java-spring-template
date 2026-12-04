package com.duync.template.common.security;

import java.util.Map;
import java.util.Set;

// Interface trung gian để tránh common gọi service chọc thằng vào db
// Không đồng bộ role trên keycloak nên phải query role trong db
public interface UserAccessLoader {

    // Vì ADMIN lần đầu login sẽ không có sub nên thêm preferred_username để query role trong db
    Set<String> getRolesByKeycloakId(String keycloakId, String preferredUsername);

    Map<String, Set<String>> getAllRolePermissions();
}
