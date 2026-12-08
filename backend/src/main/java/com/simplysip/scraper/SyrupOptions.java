package com.simplysip.scraper;

import org.jsoup.nodes.Element;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Reads selectable syrups from explicitly labeled per-drink option groups. */
final class SyrupOptions {
    private static final Pattern GROUP = Pattern.compile(
            "(?i)^(?:(?:choose|select|add)\\s+(?:your\\s+|a\\s+)?)?"
                    + "(?:syrups?|syrup (?:flavors?|options?|choices?)|flavo(?:u)?r syrups?)"
                    + "(?:\\s*\\(optional\\))?$"
    );
    private static final Pattern PRICE = Pattern.compile("\\s*(?:\\+\\s*)?\\$\\s*\\d+(?:\\.\\d{1,2})?.*$");

    private SyrupOptions() { }

    static void extract(Element product, Drink drink) {
        Set<String> choices = new LinkedHashSet<>(drink.syrupTypes);
        for (Element group : product.select("fieldset, select, [role=group], [data-testid=OptionGroup], "
                + "[class*=modifier-group], [class*=modifierGroup], [class*=option-group], [class*=optionGroup]")) {
            if (!isSyrupGroup(group)) continue;
            for (Element option : group.select("option, label, [role=option], [role=presentation], button, li, [data-testid=OptionItem]")) {
                // Only use the leaf option; nested controls must not make one giant choice.
                if (!option.children().select("option, label, [role=option], [role=presentation], button, li, [data-testid=OptionItem]").isEmpty()) continue;
                String name = PRICE.matcher(option.text().trim()).replaceFirst("")
                        .replaceAll("\\s+", " ").trim();
                if (!name.isEmpty() && name.length() <= 60 && !name.matches("(?i)^(none|no syrup|skip|remove|quantity|\\d+)$")) {
                    choices.add(name);
                }
            }
        }
        drink.syrupTypes.clear();
        drink.syrupTypes.addAll(choices);
    }

    /** Charges for syrup add-ons are not the base drink price. */
    static Element withoutSyrupGroups(Element product) {
        Element copy = product.clone();
        for (Element group : copy.select("fieldset, select, [role=group], [data-testid=OptionGroup], "
                + "[class*=modifier-group], [class*=modifierGroup], [class*=option-group], [class*=optionGroup]")) {
            if (isSyrupGroup(group)) group.remove();
        }
        return copy;
    }

    private static boolean isSyrupGroup(Element group) {
        String title = group.attr("aria-label").trim();
        if (title.isEmpty() && group.hasAttr("aria-labelledby") && group.ownerDocument() != null) {
            String id = group.attr("aria-labelledby").trim().split("\\s+")[0];
            Element heading = group.ownerDocument().getElementById(id);
            if (heading != null) title = heading.text().trim();
        }
        if (title.isEmpty()) {
            Element heading = group.selectFirst("legend, h2, h3, h4, [class*=group-title], [class*=groupTitle]");
            if (heading != null) title = heading.ownText().trim();
        }
        return GROUP.matcher(title).matches();
    }
}
