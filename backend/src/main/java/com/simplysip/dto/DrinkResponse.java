package com.simplysip.dto;

import com.simplysip.model.Drink;
import com.simplysip.model.DrinkSize;
import com.simplysip.model.NutritionFacts;
import com.simplysip.util.AllergenNames;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Getter
public class DrinkResponse {

    private static final Pattern OUNCE_LABEL = Pattern.compile("(?i)(\\d+(?:\\.\\d+)?)\\s*(?:fl\\s*)?oz\\b");

    private final Long id;
    private final String name;
    private final String category;
    private final String description;
    private final String sourceUrl;
    private final String imageUrl;
    private final boolean allergensKnown;
    private final List<String> allergens;
    private final List<String> tags;
    private final List<String> milkTypes;
    private final List<String> syrupTypes;
    private final LocationResponse location;
    private final List<DrinkSizeView> sizes;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;
    private Double averageRating;
    private Long reviewCount;

    public DrinkResponse(Drink drink) {
        this.id = drink.getId();
        this.name = drink.getName();
        this.category = drink.getCategory();
        this.description = drink.getDescription();
        this.sourceUrl = drink.getSourceUrl();
        this.imageUrl = drink.getImageUrl();
        this.allergensKnown = AllergenNames.knownLabels(drink);
        this.allergens = AllergenNames.displayLabels(drink);
        this.tags = drink.getTags() == null 
                ? List.of() 
                : drink.getTags().stream().sorted().toList();
        this.milkTypes = drink.getMilkTypes() == null 
                ? List.of() :
                 drink.getMilkTypes().stream().sorted().toList();
        this.syrupTypes = drink.getSyrupTypes() == null
                ? List.of() : drink.getSyrupTypes().stream().sorted().toList();
        this.location = drink.getLocation() == null ? null : new LocationResponse(drink.getLocation());
        this.sizes = drink.getSizes() == null
                ? List.of()
                : drink.getSizes().stream()
                        .sorted(DrinkResponse::compareSizes)
                        .map(DrinkSizeView::new)
                        .toList();
        this.createdAt = drink.getCreatedAt();
        this.updatedAt = drink.getUpdatedAt();
    }

    private static int compareSizes(DrinkSize first, DrinkSize second) {
        Double firstOz = ounces(first);
        Double secondOz = ounces(second);
        // Known volumes come first; never guess the ounces of an ambiguous label.
        if (firstOz != null && secondOz != null) {
            int byOunces = Double.compare(firstOz, secondOz);
            if (byOunces != 0) return byOunces;
        } else if (firstOz != null || secondOz != null) {
            return firstOz != null ? -1 : 1;
        }

        int byRank = Integer.compare(sizeRank(first.getSizeName()), sizeRank(second.getSizeName()));
        if (byRank != 0) return byRank;
        int byName = Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
                .compare(first.getSizeName(), second.getSizeName());
        if (byName != 0) return byName;
        return Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
                .compare(first.getVariantLabel(), second.getVariantLabel());
    }

    private static Double ounces(DrinkSize size) {
        if (size.getOunces() != null && Double.isFinite(size.getOunces()) && size.getOunces() > 0) {
            return size.getOunces();
        }
        Matcher label = OUNCE_LABEL.matcher(size.getSizeName() == null ? "" : size.getSizeName());
        if (!label.find()) return null;
        double parsed = Double.parseDouble(label.group(1));
        return parsed > 0 && Double.isFinite(parsed) ? parsed : null;
    }

    private static int sizeRank(String name) {
        if (name == null) return 5;
        String label = name.toLowerCase(Locale.ROOT).trim();
        if (label.matches(".*\\b(?:extra small|x-small|xs|small|short|tall)\\b.*")) return 0;
        if (label.matches(".*\\bregular\\b.*")) return 1;
        if (label.matches(".*\\b(?:medium|grande)\\b.*")) return 2;
        if (label.matches(".*\\b(?:extra large|x-large|xl|trenta)\\b.*")) return 4;
        if (label.matches(".*\\b(?:large|venti)\\b.*")) return 3;
        return 5;
    }
    
    // Attach calculated review statistics
    public void setRatingSummary(RatingSummaryResponse summary) {
        this.averageRating = summary.getAverageRating();
        this.reviewCount = summary.getReviewCount();
    }

    @Getter
    public static class DrinkSizeView {
        private final Long id;
        private final String sizeName;
        private final String variantLabel;
        private final Double ounces;
        private final BigDecimal price;
        private final NutritionFactsView nutritionFacts;

        public DrinkSizeView(DrinkSize size) {
            this.id = size.getId();
            this.sizeName = size.getSizeName();
            this.variantLabel = size.getVariantLabel();
            this.ounces = size.getOunces();
            this.price = size.getPrice();
            this.nutritionFacts = size.getNutritionFacts() == null
                    ? null
                    : new NutritionFactsView(size.getNutritionFacts());
        }
    }

    @Getter
    public static class NutritionFactsView {
        private final Long id;
        private final Integer calories;
        private final Double totalFatG;
        private final Double cholesterolMg;
        private final Double sodiumMg;
        private final Double carbsG;
        private final Double sugarsG;
        private final Double proteinG;
        private final Double caffeineMg;

        public NutritionFactsView(NutritionFacts facts) {
            this.id = facts.getId();
            this.calories = facts.getCalories();
            this.totalFatG = facts.getTotalFatG();
            this.cholesterolMg = facts.getCholesterolMg();
            this.sodiumMg = facts.getSodiumMg();
            this.carbsG = facts.getCarbsG();
            this.sugarsG = facts.getSugarsG();
            this.proteinG = facts.getProteinG();
            this.caffeineMg = facts.getCaffeineMg();
        }
    }
}
