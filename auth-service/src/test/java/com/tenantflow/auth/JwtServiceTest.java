package com.tenantflow.auth;

import com.tenantflow.auth.model.Role;
import com.tenantflow.auth.model.User;
import com.tenantflow.auth.security.JwtService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
            "test-secret-that-is-long-enough-for-hs256-0123456789", 900, 604800);

    private User user() {
        return User.builder()
                .id(UUID.randomUUID())
                .tenantId("acme")
                .email("saras@acme.example")
                .fullName("Saras Chandra")
                .role(Role.TENANT_ADMIN)
                .build();
    }

    @Test
    void accessTokenCarriesTenantAndRoleClaims() {
        String token = jwtService.generateAccessToken(user());
        assertEquals("acme", jwtService.parse(token).get("tenant_id", String.class));
        assertEquals("TENANT_ADMIN", jwtService.parse(token).get("role", String.class));
        assertFalse(jwtService.isRefreshToken(token));
    }

    @Test
    void refreshTokenIsDistinguishableFromAccessToken() {
        User user = user();
        String refresh = jwtService.generateRefreshToken(user);
        assertTrue(jwtService.isRefreshToken(refresh));
        assertEquals(user.getId(), jwtService.userId(refresh));
    }
}
