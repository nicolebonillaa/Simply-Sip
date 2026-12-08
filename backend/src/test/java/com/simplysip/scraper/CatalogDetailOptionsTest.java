package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogDetailOptionsTest {
    @Test
    void readsHouseMilkTeaSizesAndMilkWithoutConfusingAddOnPrices() {
        Drink house = new Drink();
        house.name = "House Milk Tea";
        var panel = Jsoup.parse("""
                <div role='dialog'>
                  <div data-testid='OptionGroup'>
                    <h3>Size<span>Select 1</span></h3>
                    <label data-testid='OptionItem'><input aria-label='Regular - $5.75'>Regular $5.75</label>
                    <label data-testid='OptionItem'><input aria-label='Large - $6.50'>Large $6.50</label>
                    <label data-testid='OptionItem'><input aria-label='X-Large - $8.50'>X-Large $8.50</label>
                  </div>
                  <div data-testid='OptionGroup'><h3>Boba Level<span>Select 1</span></h3>
                    <label data-testid='OptionItem'><input aria-label='Extra Boba - $0.75'>Extra Boba $0.75</label>
                  </div>
                  <div data-testid='OptionGroup'>
                    <h3>Milk Alternative (Optional)<span>Select up to 1</span></h3>
                    <label data-testid='OptionItem'><input aria-label='Almond Milk - $0.75'>Almond Milk $0.75</label>
                    <label data-testid='OptionItem'><input aria-label='Soy Milk'>Soy Milk</label>
                    <label data-testid='OptionItem'><input aria-label='Oat Milk - $0.75'>Oat Milk $0.75</label>
                    <label data-testid='OptionItem'><input aria-label='Coconut MIlk - $0.75'>Coconut MIlk $0.75</label>
                  </div>
                  <div data-testid='OptionGroup'><h3>Add Ons (Optional)</h3>
                    <label data-testid='OptionItem'><input aria-label='Milk Foam - $0.75'>Milk Foam $0.75</label>
                  </div>
                </div>
                """).selectFirst("[role=dialog]");
        CatalogDetailOptions.extract(panel, house);
        assertEquals(List.of("Regular", "Large", "X-Large"),
                house.sizes.stream().map(Drink.Size::label).toList());
        assertEquals(List.of("5.75", "6.50", "8.50"),
                house.sizes.stream().map(Drink.Size::price).toList());
        assertEquals(List.of("Almond", "Soy", "Oat", "Coconut"), house.milkTypes);
    }

    @Test
    void ingredientMentionOrUnrelatedPricesDoNotCreateMilkOrSizes() {
        Drink coffee = new Drink();
        var panel = Jsoup.parse("""
                <div role='dialog'><p>Made with oat milk.</p>
                  <div data-testid='OptionGroup'><h3>Add Ons (Optional)</h3>
                    <label data-testid='OptionItem'>Extra Syrup $0.75</label>
                  </div>
                </div>
                """).selectFirst("[role=dialog]");
        CatalogDetailOptions.extract(panel, coffee);
        assertTrue(coffee.sizes.isEmpty());
        assertTrue(coffee.milkTypes.isEmpty());
    }
}
