package com.simplysip.scraper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HouseRootsMenuTest {
    @Test
    void jsonLdCurrencyPricesAreNumericAndFeaturedCopiesAreRemoved() {
        var doc = Jsoup.parse("""
                <script type="application/ld+json">
                {"@type":"Menu","hasMenuSection":[
                  {"@type":"MenuSection","name":"Most Ordered","hasMenuItem":[
                    {"@type":"MenuItem","name":"Sweet Latte","description":"Agave latte",
                     "offers":{"price":"$8.00"}}]},
                  {"@type":"MenuSection","name":"Signature","hasMenuItem":[
                    {"@type":"MenuItem","name":"Sweet Latte","description":"Agave latte",
                     "offers":{"price":"$8.00"}}]}
                ]}
                </script>
                """);
        List<Drink> items = MenuFinder.fromJsonLd(doc);
        assertEquals(2, items.size());
        assertEquals("8.00", items.get(0).sizes.get(0).price());
        Map<String, Drink> found = new LinkedHashMap<>();
        items.forEach(item -> Main.add(found, item));
        Main.removeFeaturedDuplicates(found);
        assertEquals(1, found.size());
        assertEquals("Signature", found.values().iterator().next().category);
    }

    @Test
    void aDistinctFeaturedVariantIsNotDropped() {
        Drink featured = new Drink();
        featured.name = "Latte";
        featured.category = "Most Ordered";
        featured.sizes.add(new Drink.Size("Standard", "", "8.00", Map.of()));
        Drink menu = new Drink();
        menu.name = "Latte";
        menu.category = "Espresso";
        menu.sizes.add(new Drink.Size("Standard", "", "7.00", Map.of()));
        Map<String, Drink> found = new LinkedHashMap<>();
        Main.add(found, featured);
        Main.add(found, menu);
        Main.removeFeaturedDuplicates(found);
        assertEquals(2, found.size());
    }

    @Test
    void singleOriginInDripCoffeeIsKept() {
        Drink drink = new Drink();
        drink.category = "Drip Coffee";
        drink.name = "Single Origin";
        assertTrue(DrinkFilter.keep(drink));
    }

    @Test
    void renderedImageMatchesOnlyOneDrinkByExactAltText() {
        Drink latte = new Drink();
        latte.name = "Sweet Latte";
        Drink matcha = new Drink();
        matcha.name = "Matcha Dream";
        Map<String, Drink> found = new LinkedHashMap<>();
        Main.add(found, latte);
        Main.add(found, matcha);
        var page = Jsoup.parse("""
                <img alt="House Roots Coffee" src="https://images.example.com/store.jpg">
                <img alt="Sweet Latte" src="https://images.example.com/sweet.jpg">
                <img alt="Matcha Dream" src="data:image/png;base64,placeholder">
                """, "https://www.doordash.com/store/house-roots/");
        Main.attachImagesByAltText(page, found);
        assertEquals("https://images.example.com/sweet.jpg", latte.imageUrl);
        assertEquals("", matcha.imageUrl);
    }

    @Test
    void repeatedNameWithDifferentProductsDoesNotGuessThePhoto() {
        Drink one = new Drink();
        one.category = "Tea";
        one.name = "Vanilla";
        Drink two = new Drink();
        two.category = "Smoothie";
        two.name = "Vanilla";
        Map<String, Drink> found = new LinkedHashMap<>();
        Main.add(found, one);
        Main.add(found, two);
        Main.attachImagesByAltText(Jsoup.parse(
                "<img alt='Vanilla' src='https://images.example.com/vanilla.jpg'>"), found);
        assertEquals("", one.imageUrl);
        assertEquals("", two.imageUrl);
    }

    @Test
    void doorDashEmbeddedMenuImageIsMatchedToItsDrink() throws Exception {
        String menu = """
                [[{"items":[
                  {"__typename":"MenuPageItem","name":"Nitro Cold Brew",
                   "imageUrl":"https://img.cdn4dd.com/media/nitro.jpg"},
                  {"__typename":"MenuPageItem","name":"Happy Tea","imageUrl":null}
                ]}]]
                """;
        String flight = "self.__next_f.push([1,"
                + new ObjectMapper().writeValueAsString("66:" + menu) + "])";
        var page = Jsoup.parse("<script>" + flight + "</script>",
                "https://www.doordash.com/store/house-roots/");
        Drink nitro = new Drink();
        nitro.name = "Nitro Cold Brew";
        Drink tea = new Drink();
        tea.name = "Happy Tea";
        Map<String, Drink> found = new LinkedHashMap<>();
        Main.add(found, nitro);
        Main.add(found, tea);
        Main.attachDoorDashMenuImages(page, found);
        assertEquals("https://img.cdn4dd.com/media/nitro.jpg", nitro.imageUrl);
        assertEquals("", tea.imageUrl);
    }
}
