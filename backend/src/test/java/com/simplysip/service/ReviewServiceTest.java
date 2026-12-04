package com.simplysip.service;

import com.simplysip.dto.CreateReviewRequest;
import com.simplysip.dto.UpdateReviewRequest;
import com.simplysip.dto.ReviewResponse;
import com.simplysip.dto.RatingSummaryResponse;
import com.simplysip.exception.ConflictException;
import com.simplysip.exception.NotFoundException;
import com.simplysip.model.Review;
import com.simplysip.model.User;
import com.simplysip.model.Drink;
import com.simplysip.model.Location;
import com.simplysip.repository.ReviewRepository;
import com.simplysip.repository.UserRepository;
import com.simplysip.repository.DrinkRepository;
import com.simplysip.repository.LocationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReviewServiceTest {

    private ReviewRepository reviews;
    private UserRepository users;
    private DrinkRepository drinks;
    private LocationRepository locations;
    private ReviewService service;

    private User user;
    private Drink drink;
    private Location location;
    private Review review;

    // Prepare sample data before each test
    @BeforeEach
    void setUp() {

        reviews = mock(ReviewRepository.class);
        users = mock(UserRepository.class);
        drinks = mock(DrinkRepository.class);
        locations = mock(LocationRepository.class);

        service = new ReviewService(
                reviews, users, drinks, locations);

        user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setEmail("test@example.com");

        drink = new Drink();
        drink.setId(2L);

        location = new Location();
        location.setId(3L);

        review = new Review();
        review.setId(10L);
        review.setUser(user);
        review.setDrink(drink);
        review.setRating(5);
        review.setFeedback("Really good!");

        when(users.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user));
    }

    // Test creating a drink review
    @Test
    void createDrinkReview() {

        CreateReviewRequest request = new CreateReviewRequest();
        request.setDrinkId(2L);
        request.setRating(BigDecimal.valueOf(5));
        request.setFeedback("Really good!");

        when(drinks.findById(2L))
                .thenReturn(Optional.of(drink));

        when(reviews.saveAndFlush(any(Review.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response =
                service.create("test@example.com", request);

        assertEquals(5, response.getRating());
        assertEquals(2L, response.getDrinkId());
        assertEquals("testuser", response.getUsername());
        assertEquals("Really good!", response.getFeedback());
    }

    // Test creating a cafe review
    @Test
    void createCafeReview() {

        CreateReviewRequest request = new CreateReviewRequest();
        request.setLocationId(3L);
        request.setRating(BigDecimal.valueOf(4));

        when(locations.findById(3L))
                .thenReturn(Optional.of(location));

        when(reviews.saveAndFlush(any(Review.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response =
                service.create("test@example.com", request);

        assertEquals(4, response.getRating());
        assertEquals(3L, response.getLocationId());
        assertNull(response.getDrinkId());
    }

    // Prevent users from reviewing the same drink twice
    @Test
    void rejectDuplicateDrinkReview() {

        CreateReviewRequest request = new CreateReviewRequest();
        request.setDrinkId(2L);
        request.setRating(BigDecimal.valueOf(5));

        when(drinks.findById(2L))
                .thenReturn(Optional.of(drink));

        when(reviews.existsByUser_IdAndDrink_Id(1L, 2L))
                .thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.create("test@example.com", request));

        verify(reviews, never()).saveAndFlush(any(Review.class));
    }

    // Prevent duplicate cafe reviews
    @Test
    void rejectDuplicateCafeReview() {

        CreateReviewRequest request = new CreateReviewRequest();
        request.setLocationId(3L);
        request.setRating(BigDecimal.valueOf(4));

        when(locations.findById(3L))
                .thenReturn(Optional.of(location));

        when(reviews.existsByUser_IdAndLocation_Id(1L, 3L))
                .thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.create("test@example.com", request));
    }

    // Reject requests containing both a drink and cafe
    @Test
    void rejectMultipleTargets() {

        CreateReviewRequest request = new CreateReviewRequest();
        request.setDrinkId(2L);
        request.setLocationId(3L);
        request.setRating(BigDecimal.valueOf(5));

        assertThrows(IllegalArgumentException.class,
                () -> service.create("test@example.com", request));
    }

    // Retrieve existing drink reviews
    @Test
    void getDrinkReviews() {

        when(drinks.existsById(2L)).thenReturn(true);

        when(reviews.findByDrink_IdOrderByCreatedAtDesc(2L))
                .thenReturn(List.of(review));

        List<ReviewResponse> result = service.getDrinkReviews(2L);

        assertEquals(1, result.size());
        assertEquals(5, result.get(0).getRating());
    }

    // Retrieve existing cafe reviews
    @Test
    void getCafeReviews() {

        review.setDrink(null);
        review.setLocation(location);

        when(locations.existsById(3L)).thenReturn(true);

        when(reviews.findByLocation_IdOrderByCreatedAtDesc(3L))
                .thenReturn(List.of(review));

        List<ReviewResponse> result = service.getCafeReviews(3L);

        assertEquals(1, result.size());
        assertEquals(3L, result.get(0).getLocationId());
    }

    // Reject reviews for nonexistent drinks
    @Test
    void rejectMissingDrink() {

        when(drinks.existsById(99L)).thenReturn(false);

        assertThrows(NotFoundException.class,
                () -> service.getDrinkReviews(99L));
    }

    // Allow users to update their own reviews
    @Test
    void updateOwnReview() {

        UpdateReviewRequest request = new UpdateReviewRequest();
        request.setRating(BigDecimal.valueOf(3));
        request.setFeedback("Changed my opinion.");

        when(reviews.findById(10L))
                .thenReturn(Optional.of(review));

        when(reviews.saveAndFlush(any(Review.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response =
                service.update("test@example.com", 10L, request);

        assertEquals(3, response.getRating());
        assertEquals("Changed my opinion.", response.getFeedback());
    }

    // Prevent users from editing someone else's review
    @Test
    void rejectUnauthorizedUpdate() {

        User otherUser = new User();
        otherUser.setId(99L);
        review.setUser(otherUser);

        UpdateReviewRequest request = new UpdateReviewRequest();
        request.setRating(BigDecimal.valueOf(2));

        when(reviews.findById(10L))
                .thenReturn(Optional.of(review));

        assertThrows(AccessDeniedException.class,
                () -> service.update("test@example.com", 10L, request));

        verify(reviews, never()).saveAndFlush(any(Review.class));
    }

    // Allow users to delete their own reviews
    @Test
    void deleteOwnReview() {

        when(reviews.findById(10L))
                .thenReturn(Optional.of(review));

        service.delete("test@example.com", 10L);

        verify(reviews).delete(review);
    }

    // Prevent users from deleting someone else's review
    @Test
    void rejectUnauthorizedDelete() {

        User otherUser = new User();
        otherUser.setId(99L);
        review.setUser(otherUser);

        when(reviews.findById(10L))
                .thenReturn(Optional.of(review));

        assertThrows(AccessDeniedException.class,
                () -> service.delete("test@example.com", 10L));

        verify(reviews, never()).delete(any(Review.class));
    }

    // Verify drink rating summary
    @Test
    void getDrinkRatingSummary() {

        when(drinks.existsById(2L)).thenReturn(true);
        when(reviews.findAverageDrinkRating(2L)).thenReturn(4.5);
        when(reviews.countByDrink_Id(2L)).thenReturn(2L);

        RatingSummaryResponse summary =
                service.getDrinkRatingSummary(2L);

        assertEquals(4.5, summary.getAverageRating());
        assertEquals(2L, summary.getReviewCount());
    }

    // Verify cafe rating summary
    @Test
    void getCafeRatingSummary() {

        when(locations.existsById(3L)).thenReturn(true);
        when(reviews.findAverageCafeRating(3L)).thenReturn(4.0);
        when(reviews.countByLocation_Id(3L)).thenReturn(3L);

        RatingSummaryResponse summary =
                service.getCafeRatingSummary(3L);

        assertEquals(4.0, summary.getAverageRating());
        assertEquals(3L, summary.getReviewCount());
    }

    // Items without reviews should have no average rating
    @Test
    void getEmptyRatingSummary() {

        when(drinks.existsById(2L)).thenReturn(true);
        when(reviews.findAverageDrinkRating(2L)).thenReturn(null);
        when(reviews.countByDrink_Id(2L)).thenReturn(0L);

        RatingSummaryResponse summary =
                service.getDrinkRatingSummary(2L);

        assertNull(summary.getAverageRating());
        assertEquals(0L, summary.getReviewCount());
    }
}