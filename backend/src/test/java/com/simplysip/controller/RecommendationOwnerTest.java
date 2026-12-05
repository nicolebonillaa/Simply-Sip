package com.simplysip.controller;

import com.simplysip.model.User;
import com.simplysip.repository.UserRepository;
import com.simplysip.service.RecommendationService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RecommendationOwnerTest {

    private final RecommendationService recommendations =
            mock(RecommendationService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final RecommendationController controller =
            new RecommendationController(recommendations, users);

    @Test
    void personalizedEndpointsUseTheAuthenticatedAccount() {
        User alice = new User();
        alice.setId(1L);
        alice.setEmail("alice@example.com");

        when(users.findByEmail(alice.getEmail()))
                .thenReturn(Optional.of(alice));

        var auth = new UsernamePasswordAuthenticationToken(
            alice.getEmail(),
            null,
            java.util.List.of()
        );

        controller.recommendDrinks(auth, null, null, null, null);
        controller.recommendCafes(auth, null, null, null, null);
        controller.recommendHome(auth, null, null);

        verify(recommendations).recommendDrinks(
                eq(1L), isNull(), isNull(), isNull(), isNull()
        );
        verify(recommendations).recommendCafes(
                eq(1L), isNull(), isNull(), isNull(), isNull()
        );
        verify(recommendations).recommendHome(
                eq(1L), isNull(), isNull()
        );
    }

    @Test
    void homeWithoutAuthenticationUsesPublicFallback() {
        controller.recommendHome(null, null, null);

        verify(recommendations).recommendHome(null, null, null);
        verifyNoInteractions(users);
    }
}