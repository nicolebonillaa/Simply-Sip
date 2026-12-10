package com.simplysip.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.simplysip.repository.UserRepository;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;
    private final long expirationMs;
    private final UserRepository users;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.expiration-ms}") long expirationMs,
            UserRepository users) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
        this.users = users;
    }

    public String generateToken(Long userId, String email) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        String authVersion = users.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"))
                .getAuthVersion();
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .issuedAt(now)
                .id(java.util.UUID.randomUUID().toString())
                .expiration(expiry);
        if (authVersion != null) builder.claim("authVersion", authVersion);
        return builder.signWith(key).compact();
    }

    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    public Long extractUserId(String token) {
        Object value = parseClaims(token).get("userId");
        if (value instanceof Integer i) {
            return i.longValue();
        }
        if (value instanceof Long l) {
            return l;
        }
        return Long.valueOf(String.valueOf(value));
    }

    public boolean isValid(String token, String email) {
        Claims claims = parseClaims(token);
        if (!claims.getSubject().equals(email) || !claims.getExpiration().after(new Date())) {
            return false;
        }
        return users.findByEmail(email).map(user -> {
            String current = user.getAuthVersion();
            return current == null || current.equals(claims.get("authVersion", String.class));
        }).orElse(false);
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
