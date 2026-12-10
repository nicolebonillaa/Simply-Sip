package com.simplysip.service;

import com.simplysip.model.PasswordResetCode;
import com.simplysip.model.User;
import com.simplysip.repository.PasswordResetCodeRepository;
import com.simplysip.repository.RefreshTokenRepository;
import com.simplysip.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PasswordResetServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
    private final RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<JavaMailSender> mailSenders = mock(ObjectProvider.class);
    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final PasswordResetService service = new PasswordResetService(
            users, codes, refreshTokens, encoder, mailSenders,
            "smtp.example.test", "reset@example.test");
    private final User user = new User();

    @BeforeEach
    void setUp() {
        user.setId(12L);
        user.setEmail("alice@example.test");
        user.setPassword("old-hash");
        when(mailSenders.getIfAvailable()).thenReturn(mailSender);
        when(users.findByEmailForReset("alice@example.test")).thenReturn(Optional.of(user));
        when(encoder.encode(any())).thenAnswer(invocation -> "hash:" + invocation.getArgument(0));
    }

    @Test
    void unknownAndGoogleAccountsDoNotReceiveCodes() {
        service.requestCode("unknown@example.test");
        user.setAuthProvider("GOOGLE");
        service.requestCode("alice@example.test");
        verifyNoInteractions(codes, mailSender);
    }

    @Test
    void sendsCodeAndRespectsCooldown() {
        service.requestCode(" ALICE@EXAMPLE.TEST ");
        verify(codes).save(any(PasswordResetCode.class));
        verify(mailSender).send(any(SimpleMailMessage.class));

        PasswordResetCode recent = activeCode();
        when(codes.findById(12L)).thenReturn(Optional.of(recent));
        service.requestCode("alice@example.test");
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
    }

    @Test
    void expiredAndLockedCodesCannotChangePassword() {
        PasswordResetCode stored = activeCode();
        stored.setExpiresAt(Instant.now().minusSeconds(1));
        when(codes.findById(12L)).thenReturn(Optional.of(stored));
        assertFalse(service.resetPassword("alice@example.test", "00000000", "new-password"));
        stored.setExpiresAt(Instant.now().plusSeconds(600));
        stored.setAttempts(5);
        assertFalse(service.resetPassword("alice@example.test", "00000000", "new-password"));
        verifyNoInteractions(refreshTokens);
        assertEquals("old-hash", user.getPassword());
    }

    @Test
    void wrongCodeUsesAnAttemptButDoesNotRevokeSessions() {
        PasswordResetCode stored = activeCode();
        when(codes.findById(12L)).thenReturn(Optional.of(stored));
        when(encoder.matches("11111111", "code-hash")).thenReturn(false);
        assertFalse(service.resetPassword("alice@example.test", "11111111", "new-password"));
        assertEquals(1, stored.getAttempts());
        verify(codes).save(stored);
        verifyNoInteractions(refreshTokens);
    }

    @Test
    void validCodeChangesPasswordAndRevokesAllExistingSessions() {
        PasswordResetCode stored = activeCode();
        when(codes.findById(12L)).thenReturn(Optional.of(stored));
        when(encoder.matches("12345678", "code-hash")).thenReturn(true);

        assertTrue(service.resetPassword("alice@example.test", "12345678", "new-password"));
        assertEquals("hash:new-password", user.getPassword());
        assertNotNull(user.getAuthVersion());
        verify(codes).delete(stored);
        verify(refreshTokens).deleteAllByUserId(eq(12L));
    }

    private PasswordResetCode activeCode() {
        PasswordResetCode stored = new PasswordResetCode();
        stored.setUser(user);
        stored.setCodeHash("code-hash");
        stored.setSentAt(Instant.now());
        stored.setExpiresAt(Instant.now().plusSeconds(600));
        return stored;
    }
}
