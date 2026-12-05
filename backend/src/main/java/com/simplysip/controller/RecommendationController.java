package com.simplysip.controller;

import com.simplysip.dto.CafeRecommendationResponse;
import com.simplysip.dto.DrinkFilterOptions;
import com.simplysip.dto.HomeRecommendationResponse;
import com.simplysip.dto.ScoredDrinkResponse;
import com.simplysip.exception.NotFoundException;
import com.simplysip.repository.UserRepository;
import com.simplysip.service.RecommendationService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final UserRepository users;

    public RecommendationController(
            RecommendationService recommendationService,
            UserRepository users
    ) {
        this.recommendationService = recommendationService;
        this.users = users;
    }

    @GetMapping
    public List<ScoredDrinkResponse> recommend(
            Authentication authentication,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer maxCalories,
            @RequestParam(required = false) Double maxSugar,
            @RequestParam(required = false) Double maxCaffeine,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false) String excludeAllergens,
            @RequestParam(required = false) Boolean includeUnknownAllergens,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double maxDistance
    ) {
        Double filterLat = maxDistance == null ? null : lat;
        Double filterLng = maxDistance == null ? null : lng;

        DrinkFilterOptions filters = DrinkFilterOptions.builder()
                .category(category)
                .locationId(locationId)
                .q(q)
                .maxCalories(maxCalories)
                .maxSugar(maxSugar)
                .maxCaffeine(maxCaffeine)
                .minPrice(minPrice)
                .maxPrice(maxPrice)
                .excludeAllergens(excludeAllergens)
                .includeUnknownAllergens(includeUnknownAllergens)
                .maxDistance(maxDistance)
                .build();

        return recommendationService.recommend(
                currentUserId(authentication),
                filters,
                filterLat,
                filterLng
        );
    }

    @GetMapping("/drinks")
    public List<ScoredDrinkResponse> recommendDrinks(
            Authentication authentication,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double radiusMiles,
            @RequestParam(required = false) Integer limit
    ) {
        return recommendationService.recommendDrinks(
                currentUserId(authentication),
                lat,
                lng,
                radiusMiles,
                limit
        );
    }

    @GetMapping("/cafes")
    public List<CafeRecommendationResponse> recommendCafes(
            Authentication authentication,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double radiusMiles,
            @RequestParam(required = false) Integer limit
    ) {
        return recommendationService.recommendCafes(
                currentUserId(authentication),
                lat,
                lng,
                radiusMiles,
                limit
        );
    }

    @GetMapping("/home")
    public HomeRecommendationResponse recommendHome(
            Authentication authentication,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng
    ) {
        boolean guest = authentication == null
                || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated();

        return recommendationService.recommendHome(
                guest ? null : currentUserId(authentication),
                lat,
                lng
        );
    }

    private Long currentUserId(Authentication authentication) {
        if (authentication == null) {
            throw new AuthenticationCredentialsNotFoundException(
                    "Sign in required"
            );
        }

        return users.findByEmail(authentication.getName())
                .orElseThrow(
                        () -> new NotFoundException("Authenticated user not found")
                )
                .getId();
    }
}