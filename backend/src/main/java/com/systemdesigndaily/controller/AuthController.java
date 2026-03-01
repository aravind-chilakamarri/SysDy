package com.systemdesigndaily.controller;

import com.systemdesigndaily.dto.AuthRequest;
import com.systemdesigndaily.dto.AuthResponse;
import com.systemdesigndaily.dto.RegisterRequest;
import com.systemdesigndaily.dto.TwoFactorSetupResponse;
import com.systemdesigndaily.dto.TwoFactorStatusResponse;
import com.systemdesigndaily.dto.TwoFactorVerifyRequest;
import com.systemdesigndaily.entity.User;
import com.systemdesigndaily.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@Tag(name = "Authentication", description = "User registration and login")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new user")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request.email(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with email and password")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
        AuthResponse response = authService.login(
                request.email(),
                request.password(),
                request.totpCode()
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/2fa/verify")
    @Operation(summary = "Complete login with TOTP code (use temp token from login when requires_totp)")
    public ResponseEntity<AuthResponse> verifyTotp(@RequestHeader("Authorization") String authorization,
                                                   @Valid @RequestBody TwoFactorVerifyRequest body) {
        String token = null;
        if (StringUtils.hasText(authorization) && authorization.startsWith(BEARER_PREFIX)) {
            token = authorization.substring(BEARER_PREFIX.length());
        }
        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        AuthResponse response = authService.verifyTotpForLogin(token, body.code());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user")
    public ResponseEntity<?> me(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = authService.getCurrentUser(principal);
        return ResponseEntity.ok(Map.of(
                "id", user.getId(),
                "email", user.getEmail()
        ));
    }

    @GetMapping("/2fa/status")
    @Operation(summary = "Get 2FA status for current user")
    public ResponseEntity<TwoFactorStatusResponse> get2faStatus(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(authService.get2faStatus(principal));
    }

    @PostMapping("/2fa/setup")
    @Operation(summary = "Start 2FA setup (returns secret and QR URL)")
    public ResponseEntity<TwoFactorSetupResponse> setup2fa(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(authService.setup2fa(principal));
    }

    @PostMapping("/2fa/verify-setup")
    @Operation(summary = "Verify TOTP code and enable 2FA")
    public ResponseEntity<Void> verify2faSetup(@AuthenticationPrincipal UserDetails principal,
                                               @Valid @RequestBody TwoFactorVerifyRequest body) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        authService.verify2faSetup(principal, body.code());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/2fa/disable")
    @Operation(summary = "Disable 2FA for current user")
    public ResponseEntity<Void> disable2fa(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        authService.disable2fa(principal);
        return ResponseEntity.noContent().build();
    }
}
