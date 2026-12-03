package com.simplysip.controller;

import com.simplysip.dto.CreateReviewRequest;
import com.simplysip.dto.UpdateReviewRequest;
import com.simplysip.dto.ReviewResponse;
import com.simplysip.dto.RatingSummaryResponse; 
import com.simplysip.service.ReviewService;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    // Create a new drink or cafe review
    @PostMapping
    public ResponseEntity<ReviewResponse> create(
            @Valid @RequestBody CreateReviewRequest request,
            Authentication authentication) {

        ReviewResponse result = service.create(
                authentication.getName(), request);

        return ResponseEntity.created(
                URI.create("/api/reviews/" + result.getId()))
                .body(result);
    }

    // Retrieve reviews for a specific drink
    @GetMapping("/drinks/{drinkId}")
    public List<ReviewResponse> getDrinkReviews(
            @PathVariable Long drinkId) {

        return service.getDrinkReviews(drinkId);
    }

    // Retrieve reviews for a specific cafe
    @GetMapping("/cafes/{locationId}")
    public List<ReviewResponse> getCafeReviews(
            @PathVariable Long locationId) {

        return service.getCafeReviews(locationId);
    }

    // Update a review owned by the authenticated user
    @PutMapping("/{reviewId}")
    public ResponseEntity<ReviewResponse> update(
            @PathVariable Long reviewId,
            @Valid @RequestBody UpdateReviewRequest request,
            Authentication authentication) {

        ReviewResponse result = service.update(
                authentication.getName(),
                reviewId,
                request);

        return ResponseEntity.ok(result);
    }

    // Delete a review owned by the authenticated user
    @DeleteMapping("/{reviewId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long reviewId,
            Authentication authentication) {

        service.delete(
                authentication.getName(),
                reviewId);

        return ResponseEntity.noContent().build();
    }


    // Retrieve the average rating and review count for a drink
    @GetMapping("/drinks/{drinkId}/summary")
    public RatingSummaryResponse getDrinkRatingSummary(
            @PathVariable Long drinkId) {

        return service.getDrinkRatingSummary(drinkId);
    }

    // Retrieve the average rating and review count for a cafe
    @GetMapping("/cafes/{locationId}/summary")
    public RatingSummaryResponse getCafeRatingSummary(
            @PathVariable Long locationId) {

        return service.getCafeRatingSummary(locationId);
    }
}
