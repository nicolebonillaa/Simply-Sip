package com.simplysip.scraper;

import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads size prices and milk alternatives from an opened catalog item dialog. */
final class CatalogDetailOptions {
    private static final Pattern SIZE_NAME = Pattern.compile(
            "(?i)^(?:regular|large|x-large|extra large|small|medium|mini|tall|grande|venti|\\d{1,2}\\s*oz)$");

    private CatalogDetailOptions() { }

    static void extract(Element dialog, Drink drink) {
        List<Drink.Size> sizes = new ArrayList<>();
        for (Element group : dialog.select("[data-testid=OptionGroup]")) {
            Element title = group.selectFirst("h3");
            if (title == null || !title.ownText().trim().equalsIgnoreCase("Size")) continue;
            for (Element item : group.select("[data-testid=OptionItem]")) {
                Element input = item.selectFirst("input[aria-label]");
                String choice = input == null ? item.text().trim() : input.attr("aria-label").trim();
                String name = choice.replaceFirst("\\s*(?:-\\s*)?\\$.*$", "").trim();
                if (!SIZE_NAME.matcher(name).matches()) continue;
                Matcher price = Extractors.PRICE.matcher(choice);
                sizes.add(new Drink.Size(name, "", price.find() ? price.group(1) : "", new LinkedHashMap<>()));
            }
        }
        // The dialog only gives calories for the default recipe, not a value
        // for each size. Do not assign that number to every size.
        if (!sizes.isEmpty()) drink.sizes = sizes;
        MilkOptions.extract(dialog, drink);
        SyrupOptions.extract(dialog, drink);
    }
}
