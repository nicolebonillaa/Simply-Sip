package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ToastMenuFixTest {
    @Test
    void productPagesDoNotBecomeCategoryPages() {
        var page = Jsoup.parse("""
                <a href='/menu/bounce/group_123/item-tea_123'>Tea $5.00</a>
                <a href='/menu/bounce/group_123/item-coffee_456'>Coffee $5.00</a>
                <a href='/menu/drinks/coffee'>Coffee category</a>
                """, "https://bouncebobalounge.toast.site/menu");
        Map<String, String> categories = MenuFinder.pathCategoryLinks(page);
        assertEquals(1, categories.size());
        assertTrue(categories.containsKey("https://bouncebobalounge.toast.site/menu/drinks/coffee"));
    }

    @Test
    void bounceDessertNamedBeveragesStayAndSideToppingsGo() {
        Drink mango = new Drink();
        mango.category = "Drinks";
        mango.name = "Mango Sticky Rice";
        mango.url = "https://bouncebobalounge.toast.site/menu/bounce/group_123/item-mango_123";
        assertTrue(DrinkFilter.keep(mango));
        mango.name = "Frozen Flan";
        assertTrue(DrinkFilter.keep(mango));

        Drink topping = new Drink();
        topping.category = "Sides";
        topping.name = "Coffee Jelly on the side";
        assertFalse(DrinkFilter.keep(topping));
    }
}
