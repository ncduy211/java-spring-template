package com.duync.smart_wms_service.common.security;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RolePermissionCache implements PermissionResolver {

    UserAccessLoader userAccessLoader;

    static long LAZY_MIN_INTERVAL_MS = 10_000;

    // Thời điểm gần nhất nạp lại caches
    AtomicLong lastReloadAt = new AtomicLong(0);

    AtomicReference<Map<String, Set<String>>> rolePermissionCache = new AtomicReference<>(Map.of());

    // Lấy list permission từ list roles
    @Override
    public Set<String> permissionsOf(Collection<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return Set.of();
        }
        Map<String, Set<String>> listRolePermission = rolePermissionCache.get();

        Set<String> permissions = new HashSet<>();

        if (hasUnknownRole(listRolePermission, roles)) {
            listRolePermission = getCacheIfHasUnknownRole();
        }

        for (String role : roles) {
            permissions.addAll(listRolePermission.getOrDefault(role, Set.of()));
        }

        return permissions;
    }

    // Tự động nạp lại cache mới nhất trong db sau 300000 (5 phút)
    @PostConstruct
    @Scheduled(fixedRateString = "${app.admin.refresh-ms:300000}", initialDelayString = "${app.admin.refresh-ms:300000}")
    public void refreshCache() {
        lastReloadAt.set(System.currentTimeMillis());

        Map<String, Set<String>> newPermissionCache = userAccessLoader.getAllRolePermissions();

        if (newPermissionCache.isEmpty()) {
            log.warn("Không nạp được role-permission từ database. Giữ nguyên cache cũ.");
            return;
        }

        rolePermissionCache.set(newPermissionCache);

        log.info("Reloaded role-permission cache với {} roles", newPermissionCache.size());
    }

    // Kiểm tra xem có role nào chưa có trong cache không
    private boolean hasUnknownRole(Map<String, Set<String>> map, Collection<String> roles) {
        for (String role : roles) {
            if (!map.containsKey(role)) {
                return true;
            }
        }
        return false;
    }

    // Tự nạp lại cache nấu gặp role lạ chưa có trong cache
    // Trả cache mới sau khi nạp
    // Nếu đã nạp trong khoảng LAZY_MIN_INTERVAL_MS thì trả cache cũ
    private Map<String, Set<String>> getCacheIfHasUnknownRole() {
        long now = System.currentTimeMillis();
        long last = lastReloadAt.get();

        if (now - last < LAZY_MIN_INTERVAL_MS) {
            return rolePermissionCache.get();
        }

        if (lastReloadAt.compareAndSet(last, now)) {
            refreshCache();
        }

        return rolePermissionCache.get();
    }

}
