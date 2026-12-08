package com.simplysip.util;

import com.simplysip.model.Allergen;
import com.simplysip.model.Drink;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AllergenNamesTest {
    private static Drink drink(boolean known, String... names) {
        Drink drink = new Drink();
        drink.setAllergensKnown(known);
        for (String name : names) {
            Allergen allergen = new Allergen();
            allergen.setName(name);
            drink.getAllergens().add(allergen);
        }
        return drink;
    }

    @Test
    void aliasesMatchTheSameAvoidanceFilter() {
        assertFalse(AllergenNames.matchesAvoidance(drink(true, "soybeans"), Set.of("Soy"), false));
        assertFalse(AllergenNames.matchesAvoidance(drink(true, "dairy"), Set.of("Milk"), false));
        assertFalse(AllergenNames.matchesAvoidance(drink(true, "tree nut"), Set.of("Tree nuts"), false));
        assertEquals("Coconut", AllergenNames.canonical("tree nuts (coconut)"));
        assertEquals(Set.of("Tree nuts", "Coconut"), Set.copyOf(AllergenNames.labels("tree nuts (coconut)")));
    }

    @Test
    void unknownAndContaminatedHistoricalRowsDoNotPassAvoidance() {
        assertFalse(AllergenNames.matchesAvoidance(drink(false), Set.of("Milk"), false));
        Drink ingredientList = drink(true, "milk", "sugar", "ingredients");
        assertFalse(AllergenNames.knownLabels(ingredientList));
        assertFalse(AllergenNames.matchesAvoidance(ingredientList, Set.of("Soy"), false));
        assertTrue(AllergenNames.displayLabels(ingredientList).isEmpty());
    }

    @Test
    void knownLabelsWithoutTheAvoidedAllergenCanPass() {
        assertTrue(AllergenNames.matchesAvoidance(drink(true, "wheat"), Set.of("Milk"), false));
        assertFalse(AllergenNames.matchesAvoidance(drink(true, "tree nuts (coconut)"), Set.of("Coconut"), false));
        assertFalse(AllergenNames.matchesAvoidance(drink(true, "tree nuts (coconut)"), Set.of("Tree nuts"), false));
    }
}
