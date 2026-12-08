package com.simplysip.repository;

import com.simplysip.model.Drink;
import com.simplysip.model.DrinkSize;
import com.simplysip.model.Location;
import com.simplysip.model.NutritionFacts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.datasource.hikari.connection-init-sql=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class DrinkRepositoryFilterTest {
    @Autowired DrinkRepository drinks;
    @Autowired LocationRepository locations;

    @Test
    void allSelectedLimitsMustMatchTheSameSize() {
        Location cafe = new Location();
        cafe.setCafeName("Filter test cafe");
        cafe = locations.save(cafe);

        Drink drink = new Drink();
        drink.setName("Two-size latte");
        drink.setLocation(cafe);
        addSize(drink, "Small", "4.00", 100, 10.0);
        addSize(drink, "Large", "8.00", 350, 40.0);
        drinks.saveAndFlush(drink);

        assertTrue(search(200, null, 7.0, null).isEmpty());
        assertEquals(1, search(200, null, null, null).size());
        assertEquals(1, search(null, null, 7.0, null).size());
    }

    @Test
    void priceOnlySearchIncludesSizeWithNoNutrition() {
        Location cafe = new Location();
        cafe.setCafeName("Price test cafe");
        cafe = locations.save(cafe);
        Drink drink = new Drink();
        drink.setName("Tea without nutrition");
        drink.setLocation(cafe);
        addSize(drink, "Standard", "5.00", null, null);
        drinks.saveAndFlush(drink);

        assertEquals(1, search(null, null, null, 6.0).size());
    }

    private List<Drink> search(Integer calories, Double sugar, Double minPrice, Double maxPrice) {
        return drinks.search(null, null, null, calories, sugar, null,
                minPrice, maxPrice, false, List.of("__none__"), false);
    }

    private static void addSize(Drink drink, String name, String price,
                                Integer calories, Double sugar) {
        DrinkSize size = new DrinkSize();
        size.setSizeName(name);
        size.setPrice(new BigDecimal(price));
        if (calories != null) {
            NutritionFacts facts = new NutritionFacts();
            facts.setCalories(calories);
            facts.setSugarsG(sugar);
            size.setNutritionFacts(facts);
        }
        drink.addSize(size);
    }
}
