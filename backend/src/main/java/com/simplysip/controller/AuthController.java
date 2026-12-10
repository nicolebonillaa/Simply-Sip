package com.simplysip.controller;

import com.simplysip.dto.ApiError;
import com.simplysip.dto.AuthResponse;
import com.simplysip.dto.GoogleLoginRequest;
import com.simplysip.dto.LoginRequest;
import com.simplysip.dto.RegisterRequest;
import com.simplysip.model.User;
import com.simplysip.security.JwtService;
import com.simplysip.service.AuthService;
import com.simplysip.service.RefreshTokenService;
import com.simplysip.service.PasswordResetService;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokens;
    private final JwtService jwtService;
    private final PasswordResetService passwordResetService;

    public AuthController(
            AuthService authService,
            RefreshTokenService refreshTokens,
            JwtService jwtService,
            PasswordResetService passwordResetService
    ) {
        this.authService = authService;
        this.refreshTokens = refreshTokens;
        this.jwtService = jwtService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegisterRequest request
    ) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(withRefreshToken(authService.register(request)));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest()
                    .body(new ApiError(400, ex.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest request
    ) {
        try {
            return ResponseEntity.ok(
                    withRefreshToken(authService.login(request))
            );
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError(401, "Invalid email or password"));
        }
    }

    @PostMapping("/google")
    public ResponseEntity<?> google(
            @Valid @RequestBody GoogleLoginRequest request
    ) {
        try {
            return ResponseEntity.ok(
                    withRefreshToken(
                            authService.googleLogin(request.getIdToken())
                    )
            );
        } catch (JwtException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError(
                            401,
                            "Google sign-in failed. Please try again."
                    ));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new ApiError(
                            503,
                            "Google sign-in isn't set up on the server."
                    ));
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(
            @Valid @RequestBody RefreshRequest request
    ) {
        try {
            RefreshTokenService.RotatedToken rotated =
                    refreshTokens.rotate(request.refreshToken());
            User user = rotated.user();

            return ResponseEntity.ok(new SessionResponse(
                    jwtService.generateToken(user.getId(), user.getEmail()),
                    rotated.refreshToken(),
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getUsername()
            ));
        } catch (BadCredentialsException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError(401, "Session expired. Please log in."));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshRequest request
    ) {
        refreshTokens.revoke(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password/forgot")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestCode(request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password/reset")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        if (!passwordResetService.resetPassword(
                request.email(), request.code(), request.newPassword())) {
            return ResponseEntity.badRequest()
                    .body(new ApiError(400, "Invalid or expired reset code."));
        }
        return ResponseEntity.noContent().build();
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {}

    public record ResetPasswordRequest(
            @NotBlank @Email String email,
            @NotBlank String code,
            @NotBlank @Size(min = 8, max = 100) String newPassword) {}

    private SessionResponse withRefreshToken(AuthResponse response) {
        return new SessionResponse(
                response.getToken(),
                refreshTokens.issue(response.getUserId()),
                response.getUserId(),
                response.getName(),
                response.getEmail(),
                response.getUsername()
        );
    }

    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record SessionResponse(
            String token,
            String refreshToken,
            Long userId,
            String name,
            String email,
            String username
    ) {}
}
