package com.simplysip.repository;

import com.simplysip.model.Drink;
import com.simplysip.model.DrinkSize;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DrinkSizeRepository extends JpaRepository<DrinkSize, Long> {

    @Query("""
            SELECT s FROM DrinkSize s
            WHERE s.drink = :drink
              AND LOWER(s.sizeName) = LOWER(:sizeName)
              AND (
                    (:variantLabel IS NULL AND s.variantLabel IS NULL)
                 OR LOWER(s.variantLabel) = LOWER(:variantLabel)
              )
            """)
    Optional<DrinkSize> findByDrinkAndSizeNameAndVariantLabel(
            @Param("drink") Drink drink,
            @Param("sizeName") String sizeName,
            @Param("variantLabel") String variantLabel);
}
