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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.sql.SQLIntegrityConstraintViolationException;

@Service
@Transactional
public class ReviewService {

    private final ReviewRepository reviews;
    private final UserRepository users;
    private final DrinkRepository drinks;
    private final LocationRepository locations;

    public ReviewService(
            ReviewRepository reviews,
            UserRepository users,
            DrinkRepository drinks,
            LocationRepository locations) {

        this.reviews = reviews;
        this.users = users;
        this.drinks = drinks;
        this.locations = locations;
    }

    // Identify the authenticated user
    private User getCurrentUser(String email) {
        return users.findByEmail(email)
                .orElseThrow(() ->
                        new NotFoundException("User not found"));
    }

    // Verify review ownership
    private Review getOwnedReview(String email, Long reviewId) {

        User user = getCurrentUser(email);

        Review review = reviews.findById(reviewId)
                .orElseThrow(() ->
                        new NotFoundException("Review not found"));

        if (!review.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException(
                    "You can only modify your own reviews");
        }

        return review;
    }

    // Create a drink or cafe review
    public ReviewResponse create(
            String email,
            CreateReviewRequest request) {

        User user = getCurrentUser(email);

        if (!request.isValidTarget()) {
            throw new IllegalArgumentException(
                    "Provide exactly one drink or cafe ID");
        }

        Review review = new Review();

        review.setUser(user);
        review.setRating(request.getRating().intValueExact());
        review.setFeedback(request.getFeedback());

        if (request.getDrinkId() != null) {

            Long drinkId = request.getDrinkId();

            Drink drink = drinks.findById(drinkId)
                    .orElseThrow(() ->
                            new NotFoundException("Drink not found"));

            if (reviews.existsByUser_IdAndDrink_Id(
                    user.getId(), drinkId)) {

                throw new ConflictException(
                        "You have already reviewed this drink");
            }

            review.setDrink(drink);

        } else {

            Long locationId = request.getLocationId();

            Location location = locations.findById(locationId)
                    .orElseThrow(() ->
                            new NotFoundException("Cafe not found"));

            if (reviews.existsByUser_IdAndLocation_Id(
                    user.getId(), locationId)) {

                throw new ConflictException(
                        "You have already reviewed this cafe");
            }

            review.setLocation(location);
        }

        try {
            return new ReviewResponse(reviews.saveAndFlush(review));
        } catch (DataIntegrityViolationException ex) {
            if (isDuplicateReviewConstraint(ex)) {
                String target = request.getDrinkId() != null ? "drink" : "cafe";
                throw new ConflictException(
                    "You have already reviewed this " + target);
            }
            throw ex;
        }
    }

    // Retrieve all reviews for a drink
    @Transactional(readOnly = true)
    public List<ReviewResponse> getDrinkReviews(Long drinkId) {

        if (!drinks.existsById(drinkId)) {
            throw new NotFoundException("Drink not found");
        }

        return reviews.findByDrink_IdOrderByCreatedAtDesc(drinkId)
                .stream()
                .map(ReviewResponse::new)
                .toList();
    }

    // Retrieve all reviews for a cafe
    @Transactional(readOnly = true)
    public List<ReviewResponse> getCafeReviews(Long locationId) {

        if (!locations.existsById(locationId)) {
            throw new NotFoundException("Cafe not found");
        }

        return reviews.findByLocation_IdOrderByCreatedAtDesc(locationId)
                .stream()
                .map(ReviewResponse::new)
                .toList();
    }

    // Update an existing review
    public ReviewResponse update(
            String email,
            Long reviewId,
            UpdateReviewRequest request) {

        Review review = getOwnedReview(email, reviewId);

        review.setRating(request.getRating().intValueExact());
        review.setFeedback(request.getFeedback());

        return new ReviewResponse(reviews.saveAndFlush(review));
    }

    // Delete an owned review
    public void delete(String email, Long reviewId) {

        Review review = getOwnedReview(email, reviewId);

        reviews.delete(review);
    }

    @Transactional(readOnly = true)
    public RatingSummaryResponse getDrinkRatingSummary(Long drinkId) {

        if (!drinks.existsById(drinkId)) {
            throw new NotFoundException("Drink not found");
        }

        Double averageRating = reviews.findAverageDrinkRating(drinkId);
        long reviewCount = reviews.countByDrink_Id(drinkId);

        return new RatingSummaryResponse(averageRating, reviewCount);
    }

    @Transactional(readOnly = true)
    public RatingSummaryResponse getCafeRatingSummary(Long locationId) {

        if (!locations.existsById(locationId)) {
            throw new NotFoundException("Cafe not found");
        }

        Double averageRating = reviews.findAverageCafeRating(locationId);
        long reviewCount = reviews.countByLocation_Id(locationId);

        return new RatingSummaryResponse(averageRating, reviewCount);
    }

    private static boolean isDuplicateReviewConstraint(
            DataIntegrityViolationException error) {
        Throwable cause = error;

        while (cause != null) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException constraint && isReviewUniqueKey(constraint.getConstraintName())) {
                return true;
            }

            if (cause instanceof SQLIntegrityConstraintViolationException sql && sql.getErrorCode() == 1062 && isReviewUniqueKey(sql.getMessage())) {
                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }

    private static boolean isReviewUniqueKey(String constraintName) {
        return constraintName != null
                && (constraintName.contains("uk_review_user_drink")
                    || constraintName.contains("uk_review_user_location"));
    }
}
