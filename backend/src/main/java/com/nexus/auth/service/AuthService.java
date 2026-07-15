package com.nexus.auth.service;

import com.nexus.auth.dto.AuthDtos.ChangePasswordRequest;
import com.nexus.auth.dto.AuthDtos.LoginRequest;
import com.nexus.auth.dto.AuthDtos.RegisterRequest;
import com.nexus.auth.dto.AuthDtos.TokenResponse;
import com.nexus.auth.token.JwtService;
import com.nexus.auth.token.RefreshToken;
import com.nexus.auth.token.RefreshTokenRepository;
import com.nexus.common.exception.BadRequestException;
import com.nexus.common.exception.UnauthorizedException;
import com.nexus.user.entity.User;
import com.nexus.user.service.UserService;
import com.nexus.workspace.dto.WorkspaceDtos;
import com.nexus.workspace.service.WorkspaceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Orchestrates registration, login, refresh-token rotation, and logout.
 *
 * <p>Refresh-token rotation: every successful refresh revokes the presented
 * token and issues a fresh pair. This bounds the blast radius of a leaked
 * refresh token.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RNG = new SecureRandom();

    private final UserService userService;
    private final JwtService jwtService;
    private final RefreshTokenRepository refreshRepo;
    private final WorkspaceService workspaceService;

    public AuthService(UserService userService, JwtService jwtService,
                       RefreshTokenRepository refreshRepo, WorkspaceService workspaceService) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.refreshRepo = refreshRepo;
        this.workspaceService = workspaceService;
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        User user = userService.register(req.username(), req.email(), req.password());
        // Create a default workspace for the new user
        workspaceService.create(new WorkspaceDtos.CreateWorkspaceRequest(
                req.username() + "'s Workspace", "Default workspace"), user.getId());
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest req) {
        User user;
        try {
            user = userService.findByEmail(req.email());
        } catch (com.nexus.common.exception.NotFoundException e) {
            // Same message as bad password to avoid username enumeration.
            throw new UnauthorizedException("invalid credentials");
        }
        if (!userService.checkPassword(user, req.password())) {
            throw new UnauthorizedException("invalid credentials");
        }
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BadRequestException("refresh token required");
        }
        String hash = jwtService.hashRefreshToken(rawRefreshToken);
        RefreshToken token = refreshRepo.findByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("invalid refresh token"));
        if (!token.isValid()) {
            // Possible token reuse: revoke everything for this user defensively.
            refreshRepo.revokeAllForUser(token.getUserId(), Instant.now());
            throw new UnauthorizedException("refresh token no longer valid");
        }
        // Rotate: revoke old, issue new.
        token.setRevokedAt(Instant.now());
        refreshRepo.save(token);
        User user = userService.findById(token.getUserId());
        return issueTokens(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req) {
        var principal = com.nexus.auth.security.SecurityUtils.current();
        User user = userService.findById(principal.userId());
        if (!userService.checkPassword(user, req.currentPassword())) {
            throw new UnauthorizedException("current password is incorrect");
        }
        userService.updatePassword(user.getId(), req.newPassword());
        log.info("Password changed for user {}", user.getId());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = jwtService.hashRefreshToken(rawRefreshToken);
        refreshRepo.findByTokenHash(hash).ifPresent(t -> {
            t.setRevokedAt(Instant.now());
            refreshRepo.save(t);
        });
    }

    private TokenResponse issueTokens(User user) {
        String access = jwtService.issueAccessToken(user.getId(), user.getUsername());
        String rawRefresh = generateRefreshTokenValue();
        RefreshToken refresh = new RefreshToken();
        refresh.setUserId(user.getId());
        refresh.setTokenHash(jwtService.hashRefreshToken(rawRefresh));
        refresh.setExpiresAt(Instant.now().plusSeconds(jwtService.refreshTtlSeconds()));
        refresh.setCreatedAt(Instant.now());
        refreshRepo.save(refresh);
        log.info("Issued tokens for user {}", user.getId());
        return new TokenResponse(access, rawRefresh, "Bearer", jwtService.accessTtlSeconds());
    }

    private String generateRefreshTokenValue() {
        byte[] bytes = new byte[32];
        RNG.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

}
