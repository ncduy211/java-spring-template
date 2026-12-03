package com.duync.smart_wms_service.common.security;

import java.util.Map;
import java.util.Set;

public interface UserAccessLoader {

    Set<String> getRolesByKeycloakId(String keycloakId);

    Map<String, Set<String>> getAllRolePermissions();
}
