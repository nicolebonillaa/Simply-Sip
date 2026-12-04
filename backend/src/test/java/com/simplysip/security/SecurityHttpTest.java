package com.simplysip.security;

import com.simplysip.controller.DrinkController;
import com.simplysip.controller.LocationController;
import com.simplysip.controller.RecommendationController;
import com.simplysip.controller.UserController;
import com.simplysip.dto.HomeRecommendationResponse;
import com.simplysip.model.User;
import com.simplysip.repository.UserRepository;
import com.simplysip.service.DrinkService;
import com.simplysip.service.FavoriteService;
import com.simplysip.service.LocationService;
import com.simplysip.service.ProfilePhotoService;
import com.simplysip.service.RecommendationService;
import com.simplysip.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        DrinkController.class,
        LocationController.class,
        RecommendationController.class,
        UserController.class
})
@Import({SecurityConfig.class, JwtAuthFilter.class})
class SecurityHttpTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    JwtService jwt;

    @MockBean
    CustomUserDetailsService details;

    @MockBean
    DrinkService drinks;

    @MockBean
    LocationService locations;

    @MockBean
    RecommendationService recommendations;

    @MockBean
    UserService users;

    @MockBean
    FavoriteService favorites;

    @MockBean
    ProfilePhotoService photos;

    @MockBean
    UserRepository userRepository;

    @BeforeEach
    void aliceToken() {
        User alice = new User();
        alice.setId(1L);
        alice.setName("Alice");
        alice.setEmail("alice@example.com");

        when(jwt.extractEmail("alice-token"))
                .thenReturn("alice@example.com");
        when(jwt.isValid("alice-token", "alice@example.com"))
                .thenReturn(true);

        UserDetails principal =
                org.springframework.security.core.userdetails.User
                        .withUsername("alice@example.com")
                        .password("unused")
                        .authorities("ROLE_USER")
                        .build();

        when(details.loadUserByUsername("alice@example.com"))
                .thenReturn(principal);
        when(users.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(alice));
        when(userRepository.findByEmail("alice@example.com"))
                .thenReturn(Optional.of(alice));
    }

    @Test
    void guestCannotReadPrivateData() throws Exception {
        mvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/recommendations/drinks"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/drinks"))
                .andExpect(status().isUnauthorized());

        when(jwt.extractEmail("expired-token"))
                .thenThrow(new IllegalArgumentException("Expired"));

        mvc.perform(
                get("/api/users/me")
                        .header("Authorization", "Bearer expired-token")
        ).andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedUserCannotWriteMenus() throws Exception {
        mvc.perform(post("/api/drinks")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/drinks/nutrition-facts")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/drinks/1")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/api/drinks/1")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/locations")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/locations/1")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/api/locations/1")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(drinks, locations);
    }

    @Test
    void guestCanReadPublicMenusAndHomeRecommendations()
            throws Exception {
        when(drinks.findResponses(any()))
                .thenReturn(List.of());
        when(locations.findAllResponses())
                .thenReturn(List.of());
        when(recommendations.recommendHome(
                isNull(), isNull(), isNull()
        )).thenReturn(
                new HomeRecommendationResponse(
                        List.of(), List.of(), false
                )
        );

        mvc.perform(get("/api/drinks"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/locations"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/recommendations/home"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.personalized").value(false)
                );
    }

    @Test
    void accountRoutesDoNotRevealOtherUsers() throws Exception {
        mvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));

        mvc.perform(get("/api/users/2/favorites")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/users")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isMethodNotAllowed());

        mvc.perform(get("/api/users/2")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isNotFound());
    }

    @Test
    void callerSuppliedUserIdCannotChangeRecommendationOwner()
            throws Exception {
        when(recommendations.recommendHome(
                eq(1L), isNull(), isNull()
        )).thenReturn(
                new HomeRecommendationResponse(
                        List.of(), List.of(), true
                )
        );
        when(recommendations.recommendDrinks(
                eq(1L), isNull(), isNull(), isNull(), isNull()
        )).thenReturn(List.of());

        mvc.perform(get("/api/recommendations/home?userId=2")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.personalized").value(true)
                );

        mvc.perform(get("/api/recommendations/drinks?userId=2")
                        .header("Authorization", "Bearer alice-token"))
                .andExpect(status().isOk());

        verify(recommendations)
                .recommendHome(1L, null, null);
        verify(recommendations)
                .recommendDrinks(1L, null, null, null, null);
        verify(recommendations, never())
                .recommendHome(eq(2L), any(), any());
    }
}