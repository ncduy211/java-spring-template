package com.duync.template.common.util;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.duync.template.common.constant.CommonConst;

import jakarta.servlet.http.HttpServletRequest;
import lombok.experimental.UtilityClass;

@UtilityClass
public class SecurityUtil {

    // Lấy jwt. Rỗng khi chưa qua security filter
    public Optional<Jwt> getJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            return Optional.of(jwtAuth.getToken());
        }
        return Optional.empty();
    }

    // Lấy username từ jwt. Trả về "anonymous" khi chưa qua security filter
    public String getCurrentUsername() {
        return getJwt().map(jwt -> jwt.getClaimAsString(CommonConst.CLAIM_PREFERRED_USERNAME))
                .orElse(CommonConst.ANONYMOUS_USER);
    }

    // Lấy roles. Trả về rỗng khi chưa qua security filter
    public Set<String> getRoles() {
        Set<String> roles = getAuthorities().stream()
                .filter(authority -> authority.startsWith(CommonConst.ROLE_PREFIX))
                .map(authority -> authority.substring(CommonConst.ROLE_PREFIX.length()))
                .collect(Collectors.toSet());

        return roles;
    }

    // Lấy permissions. Trả về rỗng khi chưa qua security filter
    public Set<String> getPermissions() {
        Set<String> permissions = getAuthorities().stream()
                .filter(authority -> authority.contains(CommonConst.PERMISSION_DELIMITER))
                .collect(Collectors.toSet());

        return permissions;
    }

    // Lấy keycloakId của user đang đăng nhập
    public Optional<String> getKeycloakId() {
        return getJwt().map(jwt -> jwt.getSubject());
    }

    // Lấy actor của request trong jwt
    public String getActor() {
        Optional<Jwt> jwt = getJwt();
        if (jwt.isEmpty()) {
            return CommonConst.ANONYMOUS_USER;
        }

        // Trả username của người gửi request
        String username = jwt.get().getClaimAsString(CommonConst.CLAIM_PREFERRED_USERNAME);
        if (username != null && !username.isBlank()) {
            return username;
        }

        // Trả về keycloak id nếu username trống
        String keycloakId = jwt.get().getSubject();
        if (keycloakId != null && !keycloakId.isBlank()) {
            return keycloakId;
        }

        // Trả về client id nếu cả keycloak id cũng trống
        String clientId = jwt.get().getClaimAsString(CommonConst.CLAIM_CLIENT_ID);
        if (clientId != null && !clientId.isBlank()) {
            return clientId;
        }

        return CommonConst.ANONYMOUS_USER;
    }

    // Lấy thông tin Lấy HttpServletRequest hiện tại từ RequestContextHolder
    public Optional<HttpServletRequest> getHttpRequest() {
        RequestAttributes requestAttribute = RequestContextHolder.getRequestAttributes();
        if (requestAttribute instanceof ServletRequestAttributes servletAttributes) {
            return Optional.of(servletAttributes.getRequest());
        }
        return Optional.empty();
    }

    // Kiểm tra nhanh currentUser có role này không
    public boolean hasRole(String role) {
        return role != null && getRoles().contains(role);
    }

    // Kiểm tra nhanh currentUser có permission này không
    public boolean hasPermission(String permission) {
        return permission != null && getPermissions().contains(permission);
    }

    // Lấy authority. Trả về rỗng khi chưa qua security filter
    private Set<String> getAuthorities() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken)) {
            return Set.of();
        }

        Set<String> authorities = authentication.getAuthorities().stream()
                .map(grantedAuthority -> grantedAuthority.getAuthority())
                .filter(authority -> Objects.nonNull(authority))
                .collect(Collectors.toSet());

        return authorities;
    }
}
