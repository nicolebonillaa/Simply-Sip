package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MilkOptionsTest {
    @Test
    void explicitProductChoicesBecomeImporterMilkTypes() throws Exception {
        Drink drink = new Drink();
        drink.name = "Vanilla Latte";
        Extractors.parse(Jsoup.parse("""
                <article><p>Vanilla latte made with whole milk.</p>
                  <fieldset><legend>Choose your milk</legend>
                    <label>Whole Milk</label><label>Oat Milk +$0.75</label>
                    <label>Almond Milk +$0.75</label>
                    <label>Caramel Syrup +$0.50</label>
                  </fieldset>
                  <p>Standard $7.50</p>
                </article>
                """).selectFirst("article"), drink);
        assertEquals(List.of("Whole", "Oat", "Almond"), drink.milkTypes);
        assertEquals("7.50", drink.sizes.get(0).price());

        Path file = Files.createTempFile("milk-options", ".csv");
        try {
            Main.writeCsv("Qwench", List.of(drink), file);
            String csv = Files.readString(file);
            assertTrue(csv.contains("url,milk_types"));
            assertTrue(csv.contains("Whole; Oat; Almond"));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void ingredientMentionsDoNotBecomeOptions() {
        Drink drink = new Drink();
        Extractors.parse(Jsoup.parse("""
                <article><p>Almond milk, vanilla syrup and espresso.</p>
                  <fieldset><legend>Choose your syrup</legend>
                    <label>Vanilla</label><label>Caramel</label>
                  </fieldset>
                </article>
                """).selectFirst("article"), drink);
        assertTrue(drink.milkTypes.isEmpty());
    }

    @Test
    void chowbusMilkPanelCapturesSubstitutionsOnlyForItsDrink() {
        Drink tiger = new Drink();
        tiger.name = "tiger boba";
        var panel = Jsoup.parse("""
                <section><h2>(19) Tiger Boba</h2>
                  <div role="group" aria-labelledby="milk-title">
                    <h3 id="milk-title">Milk alternative</h3>
                    <div role="presentation"><span>Sub almond milk</span><span>+ $0.75</span><input type="checkbox"></div>
                    <div role="presentation"><span>Sub soy milk</span><span>+ $0.75</span><input type="checkbox"></div>
                  </div>
                  <div role="group" aria-labelledby="topping-title"><h3 id="topping-title">Extra topping</h3>
                    <div role="presentation"><span>Ice cream</span></div>
                  </div>
                </section>
                """);
        MilkOptions.extract(panel.body(), tiger);
        assertEquals(List.of("Almond", "Soy"), tiger.milkTypes);
        Drink other = new Drink();
        assertTrue(other.milkTypes.isEmpty());
    }
}
