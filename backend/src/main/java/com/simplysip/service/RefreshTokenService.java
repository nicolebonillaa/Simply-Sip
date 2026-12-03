package com.simplysip.service;

import com.simplysip.model.RefreshToken;
import com.simplysip.model.User;
import com.simplysip.repository.RefreshTokenRepository;
import com.simplysip.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository tokens;
    private final UserRepository users;
    private final SecureRandom random = new SecureRandom();
    private final long lifetimeDays;

    public RefreshTokenService(
            RefreshTokenRepository tokens,
            UserRepository users,
            @Value("${app.auth.refresh-days:30}") long lifetimeDays
    ) {
        this.tokens = tokens;
        this.users = users;
        this.lifetimeDays = lifetimeDays;
    }

    @Transactional
    public String issue(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Invalid session"));
        return create(user);
    }

    @Transactional
    public RotatedToken rotate(String value) {
        RefreshToken old = tokens.findByTokenHash(hash(value))
                .orElseThrow(() -> new BadCredentialsException("Invalid session"));

        if (!old.getExpiresAt().isAfter(Instant.now())) {
            tokens.delete(old);
            throw new BadCredentialsException("Session expired");
        }

        User user = old.getUser();
        tokens.delete(old);
        tokens.flush();

        return new RotatedToken(user, create(user));
    }

    @Transactional
    public void revoke(String value) {
        if (value == null || value.isBlank()) return;
        tokens.findByTokenHash(hash(value)).ifPresent(tokens::delete);
    }

    private String create(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String value = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        RefreshToken stored = new RefreshToken();
        stored.setTokenHash(hash(value));
        stored.setUser(user);
        stored.setExpiresAt(Instant.now().plusSeconds(lifetimeDays * 86_400));
        tokens.save(stored);
        return value;
    }

    private String hash(String value) {
        if (value == null || value.isBlank()) {
            throw new BadCredentialsException("Invalid session");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public record RotatedToken(User user, String refreshToken) {}
}