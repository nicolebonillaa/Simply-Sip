package com.simplysip.scraper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BobaTimeFilterTest {
    private static Drink item(String category, String name) {
        Drink drink = new Drink();
        drink.category = category;
        drink.name = name;
        return drink;
    }

    @Test
    void keepsBobaTimeDrinksPreviouslyRejectedAsFood() {
        assertTrue(DrinkFilter.keep(item("Signature Coffee", "Cookie Cream Einspanner")));
        assertTrue(DrinkFilter.keep(item("Frosty Milk", "#2 Frosty Milk w/ Boba & Pudding")));
        assertTrue(DrinkFilter.keep(item("Frosty Milk", "#4 Frosty Milk w/ Caramel, Boba & Pudding")));
    }

    @Test
    void stillExcludesStandaloneDessertsAndFood() {
        assertFalse(DrinkFilter.keep(item("Cake / Dessert", "Cookie Cream Cake")));
        assertFalse(DrinkFilter.keep(item("Frosty Milk", "Milk Pudding")));
        assertFalse(DrinkFilter.keep(item("Hot Food", "Popcorn Chicken")));
    }
}
