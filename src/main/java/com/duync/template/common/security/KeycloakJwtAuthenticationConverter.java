package com.duync.template.common.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Set;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.duync.template.common.constant.CommonConst;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final PermissionResolver permissionResolver;
    private final UserAccessLoader userAccessLoader;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities = new ArrayList<>();

        String sub = jwt.getSubject();
        String preferredUsername = jwt.getClaimAsString(CommonConst.CLAIM_PREFERRED_USERNAME);
        Set<String> roles = this.userAccessLoader.getRolesByKeycloakId(sub, preferredUsername);

        roles.forEach(role -> authorities.add(new SimpleGrantedAuthority(CommonConst.ROLE_PREFIX + role)));
        this.permissionResolver.permissionsOf(roles)
                .forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission)));

        return new JwtAuthenticationToken(jwt, authorities);
    }
}
