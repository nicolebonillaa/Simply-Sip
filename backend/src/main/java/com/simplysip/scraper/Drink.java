package com.simplysip.scraper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
public final class Drink {
    public String category = "Menu";
    public String name = "";
    public String description = "";
    public String url = "";
    public String imageUrl = "";
    public List<String> allergens = new ArrayList<>();
    public List<String> milkTypes = new ArrayList<>();
    public List<String> syrupTypes = new ArrayList<>();
    public List<Size> sizes = new ArrayList<>();


    /** One size of the drink. price/ounces may be "" when the menu doesn't say. nutrition = label -> number. */
    public record Size(String label, String ounces, String price, Map<String, String> nutrition) {}


    public boolean hasNutrition() {
        return sizes.stream().anyMatch(s -> !s.nutrition().isEmpty());
    }

    /** Same name can identify separate products at different URLs or in different categories. */
    String identityKey() {
        String product = name.trim().toLowerCase(Locale.ROOT);
        String source = url != null && !url.isBlank()
                ? "url:" + url.trim().toLowerCase(Locale.ROOT)
                : "category:" + category.trim().toLowerCase(Locale.ROOT);
        return product + "|" + source;
    }
}
