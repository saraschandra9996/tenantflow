package com.tenantflow.auth.service;

import com.tenantflow.auth.dto.AuthDtos.AuthResponse;
import com.tenantflow.auth.dto.AuthDtos.LoginRequest;
import com.tenantflow.auth.dto.AuthDtos.MeResponse;
import com.tenantflow.auth.dto.AuthDtos.RefreshRequest;
import com.tenantflow.auth.dto.AuthDtos.RegisterRequest;
import com.tenantflow.auth.model.Role;
import com.tenantflow.auth.model.User;
import com.tenantflow.auth.repository.UserRepository;
import com.tenantflow.auth.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.UUID;

/** Register / login / refresh. Refresh tokens are validated as JWTs here; in production store a hashed rotation record. */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (users.existsByTenantIdAndEmail(request.tenantId(), request.email())) {
            throw new IllegalArgumentException("Email already registered in this tenant");
        }
        User user = User.builder()
                .tenantId(request.tenantId())
                .email(request.email().toLowerCase())
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName())
                .role(request.role() == null ? Role.USER : request.role())
                .enabled(true)
                .build();
        User saved = users.save(user);
        return tokens(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = users.findByTenantIdAndEmail(request.tenantId(), request.email().toLowerCase())
                .filter(User::isEnabled)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new AccessDeniedException("Invalid credentials"));
        return tokens(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshRequest request) {
        if (!jwtService.isRefreshToken(request.refreshToken())) {
            throw new AccessDeniedException("Not a refresh token");
        }
        UUID userId = jwtService.userId(request.refreshToken());
        User user = users.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        return tokens(user);
    }

    @Transactional(readOnly = true)
    public MeResponse me(UUID userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        return new MeResponse(user.getId(), user.getTenantId(), user.getEmail(), user.getFullName(), user.getRole());
    }

    private AuthResponse tokens(User user) {
        return new AuthResponse(
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user),
                "Bearer",
                jwtService.accessTtlSeconds(),
                user.getId(), user.getTenantId(), user.getRole());
    }
}
