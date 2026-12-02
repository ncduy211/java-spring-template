package com.duync.smart_wms_service.common.security;

import java.util.Set;

public interface UserAccessLoader {

    Set<String> getRolesByKeycloakId(String keycloakId);
}
