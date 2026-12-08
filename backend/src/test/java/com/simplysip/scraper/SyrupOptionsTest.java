package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SyrupOptionsTest {
    @Test
    void readsOnlyExplicitSyrupChoicesAndKeepsIngredientsSeparate() throws Exception {
        Drink drink = new Drink();
        drink.name = "Latte";
        Extractors.parse(Jsoup.parse("""
                <article><p>Made with vanilla syrup and whole milk.</p>
                  <fieldset><legend>Choose your milk</legend><label>Oat Milk</label></fieldset>
                  <fieldset><legend>Choose your syrup (optional)</legend>
                    <label>Vanilla +$0.50</label><label>Caramel</label><label>No syrup</label>
                  </fieldset>
                  <fieldset><legend>Choose your topping</legend><label>Whipped cream</label></fieldset>
                  <p>Standard $7.50</p>
                </article>
                """).selectFirst("article"), drink);
        assertEquals(List.of("Vanilla", "Caramel"), drink.syrupTypes);
        assertEquals(List.of("Oat"), drink.milkTypes);

        var file = Files.createTempFile("syrup-options", ".csv");
        try {
            Main.writeCsv("Cafe", List.of(drink), file);
            String csv = Files.readString(file);
            assertFalse(csv.contains("\"No syrup\""));
            org.junit.jupiter.api.Assertions.assertTrue(csv.contains("milk_types,syrup_types"));
            org.junit.jupiter.api.Assertions.assertTrue(csv.contains("\"Vanilla; Caramel\""));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void descriptionsAndGenericFlavorGroupsDoNotImplySyrupChoices() {
        Drink drink = new Drink();
        Extractors.parse(Jsoup.parse("""
                <article><p>Contains vanilla syrup.</p>
                    <fieldset><legend>Choose a flavor</legend><label>Matcha</label></fieldset>
                </article>
                """).selectFirst("article"), drink);
        assertEquals(List.of(), drink.syrupTypes);
    }
}
