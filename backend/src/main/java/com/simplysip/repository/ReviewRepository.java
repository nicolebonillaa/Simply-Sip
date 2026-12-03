package com.simplysip.repository;

import com.simplysip.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    // Retrieve drink reviews
    List<Review> findByDrink_IdOrderByCreatedAtDesc(Long drinkId);

    // Retrieve cafe reviews
    List<Review> findByLocation_IdOrderByCreatedAtDesc(Long locationId);

    // Retrieve reviews written by a user
    List<Review> findByUser_Id(Long userId);

    // Check for duplicate drink reviews
    boolean existsByUser_IdAndDrink_Id(Long userId, Long drinkId);

    // Check for duplicate cafe reviews
    boolean existsByUser_IdAndLocation_Id(Long userId, Long locationId);

    // Calculate the average rating for a drink
    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.drink.id = :drinkId")
    Double findAverageDrinkRating(@Param("drinkId") Long drinkId);

    // Calculate the average rating for a cafe
    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.location.id = :locationId")
    Double findAverageCafeRating(@Param("locationId") Long locationId);

    // Count the number of reviews for a drink
    long countByDrink_Id(Long drinkId);

    // Count the number of reviews for a cafe
    long countByLocation_Id(Long locationId);
}