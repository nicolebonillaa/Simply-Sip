package com.simplysip.repository;

import com.simplysip.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByDrink_IdOrderByCreatedAtDesc(Long drinkId);

    List<Review> findByLocation_IdOrderByCreatedAtDesc(Long locationId);

    List<Review> findByUser_Id(Long userId);

    boolean existsByUser_IdAndDrink_Id(Long userId, Long drinkId);

    boolean existsByUser_IdAndLocation_Id(Long userId, Long locationId);
}