package com.enterprise.security.model;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/**
 * Spring Security authentication token carrying JWT claims.
 */
public class JwtAuthenticationToken extends AbstractAuthenticationToken {

    private final Long userId;
    private final String username;
    private final String rawToken;

    private JwtAuthenticationToken(Long userId, String username, List<String> roles, String rawToken) {
        super(roles.stream().map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList());
        this.userId = userId;
        this.username = username;
        this.rawToken = rawToken;
        setAuthenticated(true);
    }

    public static JwtAuthenticationToken authenticated(Long userId, String username, List<String> roles, String rawToken) {
        return new JwtAuthenticationToken(userId, username, roles == null ? List.of() : roles, rawToken);
    }

    @Override
    public Object getCredentials() {
        return rawToken;
    }

    @Override
    public Object getPrincipal() {
        return username;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }
}
