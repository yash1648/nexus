package com.nexus.auth.controller;

import com.nexus.auth.dto.AuthDtos;
import com.nexus.auth.security.AuthenticatedUser;
import com.nexus.auth.security.SecurityUtils;
import com.nexus.auth.service.AuthService;
import com.nexus.common.response.ApiResponse;
import com.nexus.user.entity.User;
import com.nexus.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Authentication endpoints: register, login, refresh, logout, me.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthDtos.TokenResponse>> register(
            @Valid @RequestBody AuthDtos.RegisterRequest req) {
        return ResponseEntity.status(201)
                .body(ApiResponse.created(authService.register(req)));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthDtos.TokenResponse>> login(
            @Valid @RequestBody AuthDtos.LoginRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(authService.login(req)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthDtos.TokenResponse>> refresh(
            @Valid @RequestBody AuthDtos.RefreshRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(authService.refresh(req.refreshToken())));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @RequestBody(required = false) AuthDtos.RefreshRequest req) {
        if (req != null) {
            authService.logout(req.refreshToken());
        }
        return ResponseEntity.ok(ApiResponse.ok());
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthDtos.UserResponse>> me() {
        AuthenticatedUser principal = SecurityUtils.current();
        User user = userService.findById(principal.userId());
        return ResponseEntity.ok(ApiResponse.ok(
                new AuthDtos.UserResponse(user.getId(), user.getUsername(), user.getEmail())));
    }

    @PutMapping("/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody AuthDtos.ChangePasswordRequest req) {
        authService.changePassword(req);
        return ResponseEntity.ok(ApiResponse.ok());
    }
}
