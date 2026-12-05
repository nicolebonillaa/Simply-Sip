package com.simplysip.dto;

import com.simplysip.model.Review;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class ReviewResponse {

    private final Long id;
    private final Long drinkId;
    private final Long locationId;
    private final String username;
    private final Integer rating;
    private final String feedback;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public ReviewResponse(Review review) {
        this.id = review.getId();

        this.drinkId = review.getDrink() != null
                ? review.getDrink().getId() : null;

        this.locationId = review.getLocation() != null
                ? review.getLocation().getId() : null;

        String username = review.getUser().getUsername();
        String name = review.getUser().getName();

        if (username != null && !username.isBlank()) {
            this.username = username;
        } else if (name != null && !name.isBlank()) {
            this.username = name.trim().split("\\s+")[0];
        } else {
            this.username = "Anonymous";
        }

        this.rating = review.getRating();
        this.feedback = review.getFeedback();
        this.createdAt = review.getCreatedAt();
        this.updatedAt = review.getUpdatedAt();
    }
}