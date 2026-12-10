package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CatalogCardsTest {
    @Test
    void readsUnpricedDrinksWithoutDuplicatingFeaturedCardsOrFood() {
        var page = Jsoup.parse("""
                <div data-testid='CatalogGroup.GroupsContainer' aria-label='Top 20'>
                  <div data-testid='MenuCard'><h3 data-testid='MenuCard.Title'>House Milk Tea</h3></div>
                </div>
                <div data-testid='CatalogGroup.GroupsContainer' aria-label='Milk Tea'>
                  <div data-testid='MenuCard'>
                    <img src='/house.jpg'>
                    <h3 data-testid='MenuCard.Title'>House Milk Tea</h3>
                    <p data-testid='MenuCard.Description'>Creamy tea | *contains: milk</p>
                    <p data-testid='Calories.Value'>410 calories</p>
                  </div>
                  <div data-testid='MenuCard'>
                    <h3 data-testid='MenuCard.Title'>Almond Milk Tea</h3>
                    <p data-testid='CatalogCardPrice.Price'>$6.75</p>
                  </div>
                </div>
                <div data-testid='CatalogGroup.GroupsContainer' aria-label='Hot Food'>
                  <div data-testid='MenuCard'><h3 data-testid='MenuCard.Title'>Popcorn Chicken</h3></div>
                </div>
                """, "https://order.itsbobatime.com/locations/northridge/menu");

        List<Drink> all = MenuFinder.find(page).drinks();
        assertEquals(3, all.size());
        List<Drink> drinks = all.stream().filter(DrinkFilter::keep).toList();
        assertEquals(2, drinks.size());
        Drink house = drinks.get(0);
        assertEquals("House Milk Tea", house.name);
        assertEquals("Milk Tea", house.category);
        assertEquals("", house.sizes.get(0).price());
        assertEquals("410", house.sizes.get(0).nutrition().get("Calories"));
        assertEquals("https://order.itsbobatime.com/house.jpg", house.imageUrl);
        assertEquals("6.75", drinks.get(1).sizes.get(0).price());
    }
}
