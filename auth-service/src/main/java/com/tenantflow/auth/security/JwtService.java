package com.tenantflow.auth.security;

import com.tenantflow.auth.model.Role;
import com.tenantflow.auth.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Issues HS256 JWTs. Access tokens live 15 minutes, refresh tokens 7 days.
 * The {@code tenant_id} claim is the tenant identity every downstream
 * service trusts — the gateway copies it into {@code X-Tenant-ID}.
 * Secret comes from env ({@code JWT_SECRET}); the default is dev-only
 * and must be replaced in production (min. 32 bytes for HS256).
 */
@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long accessTtlSeconds;
    private final long refreshTtlSeconds;

    public JwtService(
            @Value("${security.jwt.secret:dev-only-change-me-in-production-0123456789abcdef}") String secret,
            @Value("${security.jwt.access-ttl-seconds:900}") long accessTtlSeconds,
            @Value("${security.jwt.refresh-ttl-seconds:604800}") long refreshTtlSeconds) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlSeconds = accessTtlSeconds;
        this.refreshTtlSeconds = refreshTtlSeconds;
    }

    public String generateAccessToken(User user) {
        return buildToken(user, accessTtlSeconds, "access");
    }

    public String generateRefreshToken(User user) {
        return buildToken(user, refreshTtlSeconds, "refresh");
    }

    private String buildToken(User user, long ttlSeconds, String type) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("tenant_id", user.getTenantId())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .claim("token_type", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(signingKey)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
    }

    public boolean isRefreshToken(String token) {
        return "refresh".equals(parse(token).get("token_type", String.class));
    }

    public UUID userId(String token) {
        return UUID.fromString(parse(token).getSubject());
    }

    public Role role(String token) {
        return Role.valueOf(parse(token).get("role", String.class));
    }

    public long accessTtlSeconds() {
        return accessTtlSeconds;
    }

    SecretKey signingKey() {
        return signingKey;
    }
}
