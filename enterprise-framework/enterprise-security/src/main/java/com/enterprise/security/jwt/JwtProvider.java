package com.enterprise.security.jwt;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.enterprise.common.dto.ResultCode;
import com.enterprise.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * JWT provider using RS256 or HS256.
 * Issues access tokens (short TTL) and refresh tokens (long TTL).
 */
@Slf4j
@Component
public class JwtProvider {

    private static final String CLAIM_USER_ID    = "uid";
    private static final String CLAIM_USERNAME   = "username";
    private static final String CLAIM_ROLES      = "roles";
    private static final String CLAIM_TOKEN_TYPE = "type";
    private static final String TOKEN_ACCESS     = "access";
    private static final String TOKEN_REFRESH    = "refresh";

    @Value("${security.jwt.secret:enterprise-framework-default-secret-key-change-in-production}")
    private String secret;

    @Value("${security.jwt.access-ttl-seconds:1800}")
    private long accessTtlSeconds;

    @Value("${security.jwt.refresh-ttl-seconds:604800}")
    private long refreshTtlSeconds;

    @Value("${spring.application.name:enterprise}")
    private String issuer;

    private Algorithm algorithm() {
        return Algorithm.HMAC256(secret);
    }

    public String generateAccessToken(Long userId, String username, List<String> roles) {
        return JWT.create()
                .withIssuer(issuer)
                .withSubject(String.valueOf(userId))
                .withClaim(CLAIM_USER_ID, userId)
                .withClaim(CLAIM_USERNAME, username)
                .withClaim(CLAIM_ROLES, roles)
                .withClaim(CLAIM_TOKEN_TYPE, TOKEN_ACCESS)
                .withIssuedAt(new Date())
                .withExpiresAt(Date.from(Instant.now().plusSeconds(accessTtlSeconds)))
                .sign(algorithm());
    }

    public String generateRefreshToken(Long userId) {
        return JWT.create()
                .withIssuer(issuer)
                .withSubject(String.valueOf(userId))
                .withClaim(CLAIM_USER_ID, userId)
                .withClaim(CLAIM_TOKEN_TYPE, TOKEN_REFRESH)
                .withIssuedAt(new Date())
                .withExpiresAt(Date.from(Instant.now().plusSeconds(refreshTtlSeconds)))
                .sign(algorithm());
    }

    public DecodedJWT verify(String token) {
        try {
            return JWT.require(algorithm())
                    .withIssuer(issuer)
                    .build()
                    .verify(token);
        } catch (JWTVerificationException e) {
            log.debug("JWT verification failed: {}", e.getMessage());
            throw new BusinessException(ResultCode.TOKEN_INVALID, e.getMessage());
        }
    }

    public Map<String, Object> extractClaims(String token) {
        DecodedJWT jwt = verify(token);
        return Map.of(
                CLAIM_USER_ID,  jwt.getClaim(CLAIM_USER_ID).asLong(),
                CLAIM_USERNAME, jwt.getClaim(CLAIM_USERNAME).asString(),
                CLAIM_ROLES,    jwt.getClaim(CLAIM_ROLES).asList(String.class)
        );
    }

    public boolean isAccessToken(DecodedJWT jwt) {
        return TOKEN_ACCESS.equals(jwt.getClaim(CLAIM_TOKEN_TYPE).asString());
    }

    public long getAccessTtlSeconds() {
        return accessTtlSeconds;
    }

    public long getRefreshTtlSeconds() {
        return refreshTtlSeconds;
    }
}
