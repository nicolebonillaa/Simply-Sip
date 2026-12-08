package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

class BrowserScrapeSafetyTest {
    @Test
    void captchaCannotReplaceMenuPriceOrDescription() {
        Drink drink = new Drink();
        drink.name = "Mango Green Tea";
        drink.category = "Fruit Tea";
        drink.sizes.add(new Drink.Size("Standard", "", "5.15", new LinkedHashMap<>()));
        Document challenge = Jsoup.parse("""
                <div class='description'>Select all images with a bus. Click verify once there are none left.</div>
                <div>Mini $0.78</div>
                """);
        Extractors.mergeDetail(challenge.body(), drink);
        assertEquals("", drink.description);
        assertEquals(1, drink.sizes.size());
        assertEquals("Standard", drink.sizes.get(0).label());
        assertEquals("5.15", drink.sizes.get(0).price());
    }

    @Test
    void puddingToppingDoesNotExcludeIceBlendedDrink() {
        Drink drink = new Drink();
        drink.category = "Ice Blended";
        drink.name = "Taro Ice Blended w/Pudding";
        assertTrue(DrinkFilter.keep(drink));
        drink.category = "Desserts";
        drink.name = "Pudding";
        assertFalse(DrinkFilter.keep(drink));
    }
}
