package com.roommateconnect.controller;

import com.roommateconnect.dto.AddRoleRequest;
import com.roommateconnect.dto.ApiResponse;
import com.roommateconnect.dto.AuthResponse;
import com.roommateconnect.dto.LoginRequest;
import com.roommateconnect.dto.RefreshTokenRequest;
import com.roommateconnect.dto.RegisterRequest;
import com.roommateconnect.dto.ResendVerificationRequest;
import com.roommateconnect.dto.UserResponse;
import com.roommateconnect.dto.VerifyEmailRequest;
import com.roommateconnect.exception.UnauthorizedException;
import com.roommateconnect.service.AuthService;
import com.roommateconnect.service.EmailThrottleService;
import com.roommateconnect.service.EmailVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final EmailThrottleService emailThrottle;

    private static final String COOKIE = "rc_refresh";

    @Value("${app.jwt.refresh-token-days}")
    private long refreshTokenDays;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse user = authService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Registration successful", user));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return withCookie("Login successful", authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @CookieValue(name = COOKIE, required = false) String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Please log in again");
        }
        return withCookie("Token refreshed", authService.refresh(new RefreshTokenRequest(token)));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @CookieValue(name = COOKIE, required = false) String token) {
        if (token != null && !token.isBlank()) {
            authService.logout(new RefreshTokenRequest(token));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .body(ApiResponse.<Void>success("Logged out", null));
    }

    private ResponseEntity<ApiResponse<AuthResponse>> withCookie(String message, AuthResponse auth) {
        AuthResponse body = new AuthResponse(auth.accessToken(), null, auth.tokenType(),
                auth.expiresInSeconds(), auth.user());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookie(auth.refreshToken(), Duration.ofDays(refreshTokenDays)).toString())
                .body(ApiResponse.success(message, body));
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(maxAge)
                .build();
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verify(request.token());
        return ResponseEntity.ok(ApiResponse.<Void>success("Email verified", null));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<ApiResponse<Void>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request) {
        emailThrottle.check(request.email());
        emailVerificationService.resend(request.email());
        return ResponseEntity.ok(ApiResponse.<Void>success(
                "If the account exists and is not verified, a new link has been sent", null));
    }

    @PostMapping("/roles")
    public ResponseEntity<ApiResponse<UserResponse>> addRole(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AddRoleRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Role added", authService.addRole(userId, request.role())));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> me(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.ok(ApiResponse.success("Current user", authService.getCurrentUser(userId)));
    }
}