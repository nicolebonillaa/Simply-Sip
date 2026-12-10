package com.simplysip.scraper;

import org.jsoup.nodes.Element;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Reads explicit per-product milk choice groups. Ingredients are not choices. */
final class MilkOptions {
    private static final Pattern GROUP = Pattern.compile(
            "(?i)^(?:choose (?:your )?|select (?:your )?)?(?:type of milk|milk preference|milk|milk choice|milk options|milk type|milk alternatives?|milk substitutes?)$");
    private static final Pattern PRICE_SUFFIX = Pattern.compile("\\s*\\(?\\s*(?:\\+\\s*)?\\$\\s*\\d+(?:\\.\\d{1,2})?.*$");

    private MilkOptions() { }

    static void extract(Element product, Drink drink) {
        Set<String> choices = new LinkedHashSet<>(drink.milkTypes);
        for (Element group : groups(product)) {
            if (!isMilkGroup(group)) continue;
            for (Element option : group.select("option, label, [role=option], [role=presentation], button, li")) {
                String milk = canonical(option.text());
                if (milk != null) choices.add(milk);
            }
        }
        drink.milkTypes.clear();
        drink.milkTypes.addAll(choices);
    }

    /** Extra charges in milk groups must not be mistaken for the base drink price. */
    static String textWithoutMilkGroups(Element product) {
        Element copy = product.clone();
        for (Element group : groups(copy)) if (isMilkGroup(group)) group.remove();
        return copy.text();
    }

    private static org.jsoup.select.Elements groups(Element product) {
        return product.select("fieldset, select, [role=group], "
                + "[data-testid=OptionGroup], "
                + "[class*=modifier-group], [class*=modifierGroup], "
                + "[class*=option-group], [class*=optionGroup]");
    }

    private static boolean isMilkGroup(Element group) {
        String title = group.hasAttr("aria-label") ? group.attr("aria-label").trim() : "";
        if (title.isEmpty() && group.hasAttr("aria-labelledby")) {
            String id = group.attr("aria-labelledby").trim().split("\\s+")[0];
            Element label = group.ownerDocument() == null ? null : group.ownerDocument().getElementById(id);
            if (label != null) title = label.text().trim();
        }
        if (title.isEmpty()) {
            Element heading = group.selectFirst("legend, h2, h3, h4, [class*=group-title], [class*=groupTitle]");
            if (heading != null) title = heading.ownText().trim();
        }
        title = title.replaceFirst("(?i)\\s*\\(optional\\)\\s*$", "").trim();
        return GROUP.matcher(title).matches();
    }

    private static String canonical(String text) {
        String name = PRICE_SUFFIX.matcher(text.trim()).replaceFirst("")
                .replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT)
                .replaceFirst("^(?:sub(?:stitute)?|organic)\\s+", "");
        return switch (name) {
            case "whole", "whole milk" -> "Whole";
            case "2%", "2% milk" -> "2%";
            case "nonfat", "nonfat milk", "non-fat", "non-fat milk", "skim", "skim milk" -> "Nonfat";
            case "oat", "oat milk" -> "Oat";
            case "almond", "almond milk" -> "Almond";
            case "soy", "soy milk" -> "Soy";
            case "coconut", "coconut milk" -> "Coconut";
            case "lactose-free", "lactose-free milk", "lactose free", "lactose free milk" -> "Lactose Free";
            case "2% or low fat milk" -> "2%";
            case "half & half" -> "Half & Half";
            case "macadamia nut milk", "macadamia" -> "Macadamia";
            case "maui milk" -> "Maui Milk";
            case "heavy cream" -> "Heavy Cream";
            default -> null;
        };
    }
}
