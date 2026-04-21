package com.enterprise.security.filter;

import com.enterprise.common.constant.AppConstants;
import com.enterprise.security.jwt.JwtProvider;
import com.enterprise.security.model.JwtAuthenticationToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Extracts JWT from Authorization header and populates SecurityContext.
 * Runs once per request.
 */
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        String token = extractToken(request);
        if (StringUtils.hasText(token)) {
            try {
                var decoded = jwtProvider.verify(token);
                if (jwtProvider.isAccessToken(decoded)) {
                    Long userId   = decoded.getClaim("uid").asLong();
                    String username = decoded.getClaim("username").asString();
                    List<String> roles = decoded.getClaim("roles").asList(String.class);

                    var auth = JwtAuthenticationToken.authenticated(userId, username, roles, token);
                    SecurityContextHolder.getContext().setAuthentication(auth);

                    // Populate MDC for structured logging
                    MDC.put(AppConstants.MDC_USER_ID, String.valueOf(userId));
                }
            } catch (Exception e) {
                log.debug("JWT authentication failed: {}", e.getMessage());
                // Don't throw — let Spring Security handle unauthenticated access
            }
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(AppConstants.MDC_USER_ID);
            SecurityContextHolder.clearContext();
        }
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(AppConstants.HEADER_AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith(AppConstants.BEARER_PREFIX)) {
            return header.substring(AppConstants.BEARER_PREFIX.length()).trim();
        }
        return null;
    }
}
