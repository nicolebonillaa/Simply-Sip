package com.simplysip.service;

import com.simplysip.model.PasswordResetCode;
import com.simplysip.model.User;
import com.simplysip.repository.PasswordResetCodeRepository;
import com.simplysip.repository.RefreshTokenRepository;
import com.simplysip.repository.UserRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class PasswordResetService {
    private static final long CODE_LIFETIME_SECONDS = 10 * 60;
    private static final long RESEND_DELAY_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;

    private final UserRepository users;
    private final PasswordResetCodeRepository codes;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final String mailHost;
    private final String fromAddress;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(
            UserRepository users,
            PasswordResetCodeRepository codes,
            RefreshTokenRepository refreshTokens,
            PasswordEncoder encoder,
            ObjectProvider<JavaMailSender> mailSenders,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${app.password-reset.from:}") String fromAddress) {
        this.users = users;
        this.codes = codes;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.mailSenders = mailSenders;
        this.mailHost = mailHost;
        this.fromAddress = fromAddress;
    }

    @Transactional
    public void requestCode(String email) {
        JavaMailSender sender = sender();
        // Lock the account so concurrent requests cannot bypass the resend delay.
        users.findByEmailForReset(email.trim().toLowerCase(Locale.ROOT))
                .filter(user -> !"GOOGLE".equalsIgnoreCase(user.getAuthProvider()))
                .ifPresent(user -> sendCode(user, sender));
    }

    private void sendCode(User user, JavaMailSender sender) {
        Instant now = Instant.now();
        PasswordResetCode stored = codes.findById(user.getId()).orElse(null);
        if (stored != null && stored.getSentAt().plusSeconds(RESEND_DELAY_SECONDS).isAfter(now)) {
            return;
        }
        String code = String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
        if (stored == null) {
            stored = new PasswordResetCode();
            stored.setUser(user);
        }
        stored.setCodeHash(encoder.encode(code));
        stored.setSentAt(now);
        stored.setExpiresAt(now.plusSeconds(CODE_LIFETIME_SECONDS));
        stored.setAttempts(0);
        codes.save(stored);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(user.getEmail());
        message.setSubject("Simply Sip password reset code");
        message.setText("Your Simply Sip password reset code is " + code
                + ". It expires in 10 minutes. If you did not request it, ignore this email.");
        sender.send(message);
    }

    @Transactional
    public boolean resetPassword(String email, String code, String newPassword) {
        User user = users.findByEmailForReset(email.trim().toLowerCase(Locale.ROOT))
                .filter(account -> !"GOOGLE".equalsIgnoreCase(account.getAuthProvider()))
                .orElse(null);
        if (user == null) return false;

        PasswordResetCode stored = codes.findById(user.getId()).orElse(null);
        if (stored == null || !stored.getExpiresAt().isAfter(Instant.now())
                || stored.getAttempts() >= MAX_ATTEMPTS) {
            return false;
        }

        if (!encoder.matches(code, stored.getCodeHash())) {
            stored.setAttempts(stored.getAttempts() + 1);
            codes.save(stored);
            return false;
        }

        user.setPassword(encoder.encode(newPassword));
        user.setAuthVersion(UUID.randomUUID().toString());
        users.save(user);
        codes.delete(stored);
        refreshTokens.deleteAllByUserId(user.getId());
        return true;
    }

    private JavaMailSender sender() {
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (mailHost.isBlank() || fromAddress.isBlank() || sender == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Password reset email is not configured.");
        }
        return sender;
    }
}
