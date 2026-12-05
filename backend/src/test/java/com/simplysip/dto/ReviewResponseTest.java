package com.simplysip.dto;

import com.simplysip.model.Review;
import com.simplysip.model.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReviewResponseTest {

    @Test
    void usesFirstNameWhenUsernameIsMissing() {
        User user = new User();
        user.setName("James Smith");

        Review review = new Review();
        review.setUser(user);
        review.setRating(5);

        assertEquals("James", new ReviewResponse(review).getUsername());
    }

    @Test
    void prefersUsernameWhenPresent() {
        User user = new User();
        user.setName("James Smith");
        user.setUsername("james_sips");

        Review review = new Review();
        review.setUser(user);
        review.setRating(5);

        assertEquals("james_sips", new ReviewResponse(review).getUsername());
    }
}