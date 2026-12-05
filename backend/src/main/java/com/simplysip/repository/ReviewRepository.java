package com.simplysip.repository;

import com.simplysip.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByDrink_IdOrderByCreatedAtDesc(Long drinkId);

    List<Review> findByLocation_IdOrderByCreatedAtDesc(Long locationId);

    List<Review> findByUser_Id(Long userId);

    boolean existsByUser_IdAndDrink_Id(Long userId, Long drinkId);

    boolean existsByUser_IdAndLocation_Id(Long userId, Long locationId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.drink.id = :drinkId")
    Double findAverageDrinkRating(@Param("drinkId") Long drinkId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.location.id = :locationId")
    Double findAverageCafeRating(@Param("locationId") Long locationId);

    long countByDrink_Id(Long drinkId);

    long countByLocation_Id(Long locationId);

    interface RatingRow {
        Long getTargetId();
        Double getAverageRating();
        Long getReviewCount();
    }

    @Query("""
            SELECT r.drink.id AS targetId,
                   AVG(r.rating) AS averageRating,
                   COUNT(r) AS reviewCount
            FROM Review r
            WHERE r.drink IS NOT NULL
            GROUP BY r.drink.id
            """)
    List<RatingRow> findAllDrinkRatingSummaries();

    @Query("""
            SELECT r.location.id AS targetId,
                   AVG(r.rating) AS averageRating,
                   COUNT(r) AS reviewCount
            FROM Review r
            WHERE r.location IS NOT NULL
            GROUP BY r.location.id
            """)
    List<RatingRow> findAllCafeRatingSummaries();
}