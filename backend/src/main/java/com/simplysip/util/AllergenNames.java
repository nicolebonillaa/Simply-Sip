package com.simplysip.util;

import com.simplysip.model.Allergen;
import com.simplysip.model.Drink;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Normalizes only explicit allergen labels, never ingredient descriptions. */
public final class AllergenNames {
    private static final Map<String, String> CANONICAL = Map.ofEntries(
            Map.entry("milk", "Milk"), Map.entry("dairy", "Milk"),
            Map.entry("soy", "Soy"), Map.entry("soybeans", "Soy"),
            Map.entry("tree nut", "Tree nuts"), Map.entry("tree nuts", "Tree nuts"),
            Map.entry("tree nuts (coconut)", "Coconut"), Map.entry("coconut", "Coconut"),
            Map.entry("peanut", "Peanuts"), Map.entry("peanuts", "Peanuts"),
            Map.entry("egg", "Eggs"), Map.entry("eggs", "Eggs"),
            Map.entry("wheat", "Wheat"), Map.entry("sesame", "Sesame")
    );

    private AllergenNames() {}

    public static String canonical(String name) {
        if (name == null) return null;
        return CANONICAL.get(name.trim().toLowerCase(Locale.ROOT));
    }

    public static List<String> labels(String name) {
        String canonical = canonical(name);
        if (canonical == null) return List.of();
        // The merchant explicitly labels this item "tree nuts (coconut)".
        // Keep both avoidance choices conservative while preserving coconut separately.
        if (name.trim().equalsIgnoreCase("tree nuts (coconut)")) {
            return List.of("Tree nuts", "Coconut");
        }
        return List.of(canonical);
    }

    public static boolean knownLabels(Drink drink) {
        return drink.isAllergensKnown()
                && drink.getAllergens() != null
                && drink.getAllergens().stream().allMatch(a -> !labels(a.getName()).isEmpty());
    }

    /** Unknown or malformed historical data cannot pass an allergen avoidance filter. */
    public static boolean matchesAvoidance(Drink drink, Set<String> avoided, boolean includeUnknown) {
        if (!knownLabels(drink)) return includeUnknown;
        for (Allergen allergen : drink.getAllergens()) {
            if (labels(allergen.getName()).stream().anyMatch(avoided::contains)) return false;
        }
        return true;
    }

    public static List<String> displayLabels(Drink drink) {
        if (!knownLabels(drink)) return List.of();
        return drink.getAllergens().stream()
                .flatMap(a -> labels(a.getName()).stream())
                .distinct().sorted().toList();
    }
}
