package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MenuSectionsTest {
    @Test
    void qwenchProductLinksAreNotCategoryPagesAndDrinksKeepTheirSections() {
        Document page = Jsoup.parse("""
                <h2>Blends</h2>
                <a href='/menu/bb/'>B&amp;B</a>
                <a href='/menu/matcha-greens/'>Matcha Greens</a>
                <a href='/menu/acai-n-kale/'>Acai n Kale</a>
                <h2>Juices</h2>
                <a href='/menu/cucumber-chill/'>Cucumber Chill</a>
                <h2>Food</h2>
                <a href='/menu/avocado-quinoa/'>Avocado Quinoa</a>
                """, "https://qwenchjuice.com/menu/");

        List<Drink> drinks = MenuFinder.fromLinkCards(page);
        assertEquals(5, drinks.size());
        assertTrue(MenuFinder.pathCategoryLinks(page).isEmpty());
        Drink greens = drinks.stream().filter(d -> d.name.equals("Matcha Greens"))
                .findFirst().orElseThrow();
        Drink cucumber = drinks.stream().filter(d -> d.name.equals("Cucumber Chill"))
                .findFirst().orElseThrow();
        Drink food = drinks.stream().filter(d -> d.name.equals("Avocado Quinoa"))
                .findFirst().orElseThrow();
        assertEquals("Blends", greens.category);
        assertEquals("Juices", cucumber.category);
        assertTrue(DrinkFilter.keep(greens));
        assertTrue(DrinkFilter.keep(cucumber));
        assertFalse(DrinkFilter.keep(food));
    }

    @Test
    void otherCafeStillDiscoversRealCategoryPages() {
        Document page = Jsoup.parse("""
                <a href='/menu/drinks/coffee/'>Coffee</a>
                <a href='/menu/drinks/tea/'>Tea</a>
                """, "https://example.org/menu/");
        Map<String, String> categories = MenuFinder.pathCategoryLinks(page);
        assertEquals(2, categories.size());
        assertEquals("Coffee", categories.get("https://example.org/menu/drinks/coffee/"));
    }

    @Test
    void genericMenuLinkDoesNotTriggerAnotherMenuFetch() {
        Document page = Jsoup.parse("<a href='/menu/all/'>Menu</a>",
                "https://example.org/menu/");
        assertTrue(MenuFinder.pathCategoryLinks(page).isEmpty());
    }

    @Test
    void sameNameAtDistinctProductLinksRemainsTwoDrinks() {
        Document page = Jsoup.parse("""
                <a href='/menu/vanilla-smoothie/'>Vanilla</a>
                <a href='/menu/vanilla-milk-tea/'>Vanilla</a>
                <a href='/menu/mango/'>Mango</a>
                <a href='/menu/strawberry/'>Strawberry</a>
                """, "https://example.org/menu/");
        List<Drink> products = MenuFinder.fromLinkCards(page);
        assertEquals(4, products.size());
        Map<String, Drink> collected = new LinkedHashMap<>();
        for (Drink product : products) Main.add(collected, product);
        assertEquals(4, collected.size());
    }

    @Test
    void sameNameInSeparateCategoriesWithoutUrlsRemainsTwoDrinks() {
        Drink smoothie = new Drink();
        smoothie.name = "Vanilla";
        smoothie.category = "Smoothies";
        Drink milkTea = new Drink();
        milkTea.name = "Vanilla";
        milkTea.category = "Milk Tea";
        Map<String, Drink> collected = new LinkedHashMap<>();
        Main.add(collected, smoothie);
        Main.add(collected, milkTea);
        assertEquals(2, collected.size());
    }

    @Test
    void jsonItemsWithSameNameInDifferentCategoriesRemainSeparate() {
        List<Drink> products = MenuFinder.fromJson(List.of("""
                [
                  {"name":"Smoothies","items":[{"name":"Vanilla","price":5.50}]},
                  {"name":"Milk Tea","items":[{"name":"Vanilla","price":4.50}]}
                ]
                """));
        assertEquals(2, products.size());
        assertEquals("Smoothies", products.get(0).category);
        assertEquals("Milk Tea", products.get(1).category);
    }

    @Test
    void toGoOrderItemsWithSameNameInDifferentSectionsRemainSeparate() {
        Document page = Jsoup.parse("""
                <div class='selected-menu-section'><h1>Smoothies</h1>
                  <li id='item-preview-1'><span class='item-name'>Vanilla</span></li>
                </div>
                <div class='selected-menu-section'><h1>Milk Tea</h1>
                  <li id='item-preview-2'><span class='item-name'>Vanilla</span></li>
                </div>
                """, "https://example.org/menu/");
        List<Drink> products = MenuFinder.fromToGoOrder(page);
        assertEquals(2, products.size());
        assertEquals("Smoothies", products.get(0).category);
        assertEquals("Milk Tea", products.get(1).category);
    }
}
