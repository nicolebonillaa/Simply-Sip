package com.simplysip.scraper;


import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;


/**
 * Decides what is a drink and what is food by using the word lists below that you can edit.
 * How a drink is judged:
 *   1. CATEGORY  - "Whole Cakes" has a food word -> FOOD.  "Hot Coffee" has a drink word -> DRINK.
 *                  A category with neither (or both) is UNKNOWN.
 *   2. ITEM NAME - the LAST word usually says what it is: "Pumpkin Pie Latte" is a latte (drink),
 *                  "Coffee Cake" is a cake (food). If the last word isn't in either list, it looks
 *                  for any drink or food word in the name.
 *   3. Then:  DRINK category  -> keep everything except items that are clearly food
 *             FOOD category   -> drop everything except items that are clearly drinks
 *             UNKNOWN         -> keep only items that are clearly drinks
 *   4. Alcohol is dropped since this project is non-alcoholic drinks only.
 *
 * Every dropped item is printed at the end, so you can see mistakes and fix these lists.
 * Note: Words must be spelled out in each form you want ("cake" AND "cakes"); matching is whole-word, any case.
 */
public final class DrinkFilter {


    // ---------------------------------------------------------------------------------------
    // Add words here when the scraper keeps a food item or drops a real drink.
    // ---------------------------------------------------------------------------------------


    /** Words that mean "this is a drink". Multi-word phrases are fine. */
    static final List<String> DRINK_WORDS = List.of(
            "coffee", "coffees", "espresso", "latte", "lattes", "cappuccino", "americano", "mocha", "macchiato",
            "cortado", "cortadito", "cold brew", "brew", "brewed", "tea", "teas", "chai", "matcha", "boba",
            "bubble tea", "milk tea", "lemonade", "lemonades", "juice", "juices", "smoothie", "smoothies",
            "shake", "shakes", "milkshake", "milkshakes", "frappe", "frappes", "frappuccino", "slush", "slushes",
            "slushie", "slushies", "soda", "sodas", "cola", "kola", "malta", "water", "waters", "sparkling",
            "kombucha", "cocoa", "hot chocolate", "horchata", "mojito", "agua fresca", "refresher", "refreshers",
            "cider", "drink", "drinks", "beverage", "beverages", "punch", "cooler", "coolers", "float",
            "freeze", "blended", "frosty", "yerba mate", "beer",
            // added for coffee-shop menus (signature drinks often end in one of these)
            "flat white", "breve", "chiller", "chillers", "milk", "coke", "fizz", "shaken", "dirty soda",
            "einspanner");


    /** Words that mean "this is food / not a drink". */
    static final List<String> FOOD_WORDS = List.of(
            "cake", "cakes", "cheesecake", "cheesecakes", "cupcake", "cupcakes", "cookie", "cookies", "muffin",
            "muffins", "croissant", "croissants", "sandwich", "sandwiches", "torta", "tortas", "wrap", "wraps",
            "salad", "salads", "soup", "soups", "bread", "breads", "loaf", "baguette", "baguettes", "batard",
            "roll", "rolls", "bun", "buns", "pastry", "pastries", "tart", "tarts", "tartlet", "tartlets", "pie",
            "pies", "eclair", "eclairs", "éclair", "éclairs", "empanada", "empanadas", "croquette",
            "croquettes", "tamale", "tamales", "fries", "chips", "plato", "platos", "breakfast", "brunch",
            "lunch", "dinner", "entree", "entrees", "appetizer", "appetizers", "dessert", "desserts", "sweets",
            "savories", "savory", "pizza", "burger", "burgers", "taco", "tacos", "burrito", "burritos", "bowl",
            "bowls", "panini", "bagel", "bagels", "donut", "donuts", "doughnut", "doughnuts", "scone", "scones",
            "strudel", "strudels", "flan", "tiramisu", "mousse", "brownie", "brownies", "gelato", "ice cream",
            "sundae", "waffle", "waffles", "pancake", "pancakes", "toast", "omelette", "omelet", "quesadilla",
            "quesadillas", "nachos", "sides", "slice", "slices", "shaved ice", "acai", "topping", "toppings",
            "add-on", "add-ons", "gift", "gifts", "gift card", "merch", "merchandise", "salsa", "sauce", "sauces",
            "food", "foods", "bakery", "bakeries", "snack", "snacks", "avocado", "protein pocket",
            "protein pockets", "pocket", "pockets", "egg bite", "egg bites", "oatmeal", "overnight oats",
            "oats", "icing", "yogurt", "danish", "bite", "bites", "grilled cheese", "focaccia", "falafel",
            "protein box", "protein boxes", "box", "boxes", "fiber bar", "protein bar", "bar", "bars",
            "beef stick", "jerky", "popcorn", "madeleine", "madeleines", "biscotti", "almonds",
            "string cheese", "mozzarella", "cheese", "muesli", "bake", "bakes", "avocado", "protein pocket", "protein pockets", "pocket", "pockets",
            "egg bite", "egg bites", "oatmeal", "overnight oats", "oats",
            "icing", "yogurt", "danish", "bite", "bites",
            "grilled cheese", "focaccia", "falafel",
            "protein box", "protein boxes", "box", "boxes",
            "fiber bar", "protein bar", "bar", "bars",
            "beef stick", "jerky", "popcorn",
            "madeleine", "madeleines", "biscotti",
            "almonds", "string cheese", "mozzarella",
            "cheese", "muesli", "bake", "bakes",
            "salad", "salads", "greens", "mixed greens", "sesame-ginger dressing",
            "garbanzo", "garbanzos",
            "quinoa", "dressing", "vinaigrette", "T-shirt", "Cap", "jam", "goodies", "mixed greens",
            "greens",
            "quinoa",
            "vinaigrette",
            "dressing",
            "sesame-ginger dressing",
            "walnut",
            "walnuts",
            "cucumber",
            "cucumbers",
            "tomato",
            "tomatoes",
            "beet",
            "beets",
            "carrot",
            "carrots",
            "garbanzo beans",
            "chickpeas",
            "arugula",
            "romaine",
            "kale salad",
            "caesar",
            "power bowl",
            "grain bowl",
            "acai bowl",
            "acai bowls",
            "pitaya bowl",
            "oat bowl",
            "toast",
            "avocado toast",
            "nut butter",
            "granola", "t-shirt",
            "shirt",
            "shirts",
            "cap",
            "caps",
            "hat",
            "hats",
            "hoodie",
            "hoodies",
            "mug",
            "mugs",
            "cup",
            "cups",
            "bottle",
            "bottles",
            "sticker",
            "stickers",
            "gift set",
            "jam",
            "goodies", "granola",
            "pumpkin seeds",
            "hemp seeds",
            "brazil nuts",
            "walnuts",
            "nutella",
            "acai bowl",
            "açaí bowl",
            "bowl topping",
            "kale salad",
            "mixed greens",
            "raspberry vinaigrette",
            "sesame citrus",
            "raspberry power",
            "acai bowl",
            "açaí bowl",
            "acai bowls",
            "açaí bowls",
            "pitaya bowl",
            "pitaya bowls",
            "smoothie bowl",
            "smoothie bowls",
            "grain bowl",
            "grain bowls",
            "power bowl",
            "power bowls",
            "granola",
            "nutella",
            "pumpkin seeds",
            "hemp seeds",
            "brazil nuts",
            "walnut",
            "walnuts",
            "pecan",
            "pecans",
            "almond butter",
            "peanut butter",
            "nut butter",
            "trail mix",
            "parfait",
            "parfaits",
            "fruit bowl",
            "fruit bowls",
            "fruit cup",
            "fruit cups",
            "overnight oats",
            "steel cut oats",
            "toast",
            "avocado toast",
            "bagel sandwich",
            "breakfast sandwich",
            "breakfast wrap",
            "burrito bowl",
            "protein bowl",
            "energy bowl",
            "quinoa bowl",
            "yogurt parfait",
            "chia pudding",
            "pudding",
            "granola bowl",
            "mixed greens",
            "arugula",
            "romaine",
            "spring mix",
            "kale salad",
            "caesar salad",
            "garden salad",
            "house salad",
            "quinoa",
            "garbanzo beans",
            "chickpeas",
            "vinaigrette",
            "dressing",
            "sesame-ginger dressing",
            "raspberry vinaigrette",
            "balsamic",
            "cucumber",
            "cucumbers",
            "tomato",
            "tomatoes",
            "carrot",
            "carrots",
            "beet",
            "beets",
            "coffee cake",
            "banana loaf",
            "pumpkin loaf",
            "lemon loaf",
            "biscuit",
            "biscuits",
            "sausage",
            "bacon",
            "ham",
            "turkey",
            "chicken sandwich",
            "ham sandwich",
            "egg sandwich",
            "croissant sandwich",
            "panino",
            "paninis",
            "muffin top",
            "cake pop",
            "cake pops",
            "t-shirt",
            "shirt",
            "shirts",
            "hoodie",
            "hoodies",
            "sweatshirt",
            "sweatshirts",
            "cap",
            "caps",
            "hat",
            "hats",
            "mug",
            "mugs",
            "cup",
            "cups",
            "water bottle",
            "bottle",
            "bottles",
            "tumbler",
            "tumblers",
            "sticker",
            "stickers",
            "gift set",
            "gift sets",
            "gift box",
            "goodies",
            "protein box",
            "protein boxes",
            "egg bites",
            "egg bite",
            "cheese danish",
            "danish",
            "grilled cheese",
            "madeleines",
            "madeleine",
            "biscotti",
            "potato bake",
            "potato bakes",
            "oatmeal",
            "avocado spread",
            "topped with granola",
            "nugget",
            "nuggets",
            "strip",
            "strips",
            "tender",
            "tenders",
            "sandwich",
            "sandwiches",
            "burger",
            "burgers",
            "cheeseburger",
            "hamburger",
            "mcdouble",
            "big mac",
            "quarter pounder",
            "deluxe",
            "wrap",
            "wraps",
            "taco",
            "tacos",
            "burrito",
            "burritos",
            "biscuit",
            "biscuits",
            "mcmuffin",
            "mcgriddle",
            "sausage",
            "sausage biscuit",
            "sausage mcmuffin",
            "sausage burrito",
            "bacon",
            "ham",
            "turkey",
            "chicken",
            "grilled chicken",
            "fried chicken",
            "filet",
            "fillet",
            "hash brown",
            "hash browns",
            "fries",
            "waffle fries",
            "potato",
            "potatoes",
            "chips",
            "parfait",
            "parfaits",
            "oatmeal",
            "fruit bowl",
            "fruit cup",
            "side salad",
            "salad",
            "salads",
            "coleslaw",
            "mac and cheese",
            "macaroni",
            "soup",
            "soups",
            "bread",
            "toast",
            "bagel",
            "bagels",
            "croissant",
            "croissants",
            "muffin",
            "muffins",
            "cookie",
            "cookies",
            "brownie",
            "brownies",
            "cake",
            "cakes",
            "cake pop",
            "cake pops",
            "cupcake",
            "cupcakes",
            "danish",
            "scone",
            "scones",
            "donut",
            "donuts",
            "doughnut",
            "doughnuts",
            "pie",
            "pies",
            "loaf",
            "banana loaf",
            "lemon loaf",
            "pumpkin loaf",
            "protein box",
            "snack box",
            "breakfast",
            "lunch",
            "dinner",
            "meal",
            "combo",
            "kids meal",
            "mcchicken",
            "mcnugget",
            "mcnuggets",
            "mccrispy",
            "double cheeseburger",
            "quarter pounder",
            "big mac",
            "filet-o-fish",
            "fish sandwich",
            "sausage mcmuffin",
            "egg mcmuffin",
            "hash brown",
            "hotcakes",
            "apple pie",
            "chick-fil-a sandwich",
            "chicken sandwich",
            "spicy chicken sandwich",
            "cool wrap",
            "grilled nuggets",
            "chicken nuggets",
            "waffle fries",
            "mac & cheese",
            "kale crunch",
            "cobb salad",
            "market salad",
            "potato ball",
            "potato balls",
            "cheese roll",
            "cheese rolls",
            "croqueta",
            "croquetas",
            "empanada",
            "empanadas",
            "pastry",
            "pastries",
            "strudel",
            "strudels",
            "tart",
            "tarts",
            "served with",
            "crispy chicken",
            "waffle fries",
            "mixed greens",
            "topped with granola",
            "choice of dressing",
            "sliced tomatoes",
            "lettuce",
            "pickle chips",
            "deal",
            "deals",
            "promo",
            "promos",
            "promotion",
            "promotions",
            "happy hour",
            "coupon",
            "coupons",
            "discount",
            "discounts",
            "special offer",
            "gallon",
            "gallons",
            "jug",
            "jugs",
            "tray",
            "trays",
            "catering",
            "catering menu",
            "bulk order",
            "macaron",
            "macarons",
            "tofu",
            "fried tofu",
            "pcs",
            "piece",
            "pieces",
            "Ding Tea Deals and Happy Hours",
            "Ding Tea Catering Menu",
            "kettle",
            "electric kettle",
            "hario",
            "hario v60",
            "grinder",
            "coffee grinder",
            "brew kit",
            "brewing kit",
            "dripper",
            "v60",
            "chemex",
            "french press",
            "coffee maker",
            "coffee beans",
            "whole bean",
            "whole beans",
            "bean bag",
            "bean bags",
            "roast",
            "roasted beans",
            "single origin",
            "ethiopia",
            "colombia",
            "guatemala",
            "kenya",
            "bag of coffee",
            "financier",
            "financiers",
            "anniversary bag",
            "gift bag",
            "gift bags",
            "tote",
            "tote bag",
            "tote bags",
            "canvas bag",
            "merch",
            "merchandise",
            "small",
            "medium",
            "large",
            "xl",
            "2xl",
            "3xl",
            "4xl",
            "xl size",
            "shirt size",
            "pork",
            "pork chop",
            "rice",
            "dumpling",
            "dumplings",
            "steamed pork",
            "braised pork",
            "waffle",
            "egg waffle",
            "waffles",
            "Peanut Butter Egg Waffle",
            "fried rice",
            "potstickers",
            "chicken strip",
            "fish balls",
            "fried",
            "sandwich",
            "cracker",
            "crackers",
            "croissant",
            "twist",
            "pastry",
            "danish",
            "cake",
            "sandwich",
            "breakfast",
            "bakery",
            "food",
            "grab & go",
            "retail",
            "merchandise",
            "whole bean",
            "ground coffee",
            "k-cup",
            "k-cups",
            "pods",
            "coffee beans",
            "bagel",
            "croissant",
            "muffin",
            "scone",
            "danish",
            "parfait",
            "breakfast burrito",
            "avocado toast",
            "protein box",
            "bagel",
            "croissant",
            "sandwich",
            "breakfast sandwich",
            "wrap",
            "avocado toast",
            "toast",
            "muffin",
            "cookie",
            "brownie",
            "cake",
            "cheesecake",
            "pastry",
            "scone",
            "danish",
            "donut",
            "doughnut",
            "bread",
            "brioche",
            "oatmeal",
            "parfait",
            "yogurt",
            "burrito",
            "breakfast burrito",
            "panini",
            "salad",
            "chips",
            "snack",
            "protein box",
            "egg",
            "eggs",
            "ham",
            "turkey",
            "bacon",
            "sausage",
            "chicken",
            "tuna",
            "Double Drizzle",
            "Fruit Max",
            "Verry Berry",
            "Rio"
    );


    /** Category names that mean "a mixed list", like FEATURED ITEMS. Duplicates in these get filed under the real category. */
    static final List<String> GENERIC_CATEGORY_WORDS = List.of(
            "featured", "most ordered", "new", "popular", "favorites", "favourites", "top", "specials", "special", "seasonal",
            "limited", "recommended", "trending", "best sellers", "bestsellers", "menu", "all", "items", "latest drops",
            "holiday faves",
            "refreshing sips",
            "avengers unite",
            "view item"
    );


    /** Alcohol words. An item is dropped if it has one of these (unless it also has a NOT_ALCOHOLIC phrase). */
    static final List<String> ALCOHOL_WORDS = List.of(
            "beer", "beers", "wine", "wines", "sake", "soju", "whiskey", "whisky", "vodka", "rum", "tequila", "gin",
            "bourbon", "brandy", "champagne", "prosecco", "mimosa", "margarita", "margaritas", "cocktail",
            "cocktails", "spiked", "hard seltzer", "sangria", "liqueur", "bloody mary");


    /** If an alcohol word appears WITH one of these, the drink is fine (root beer, "Non-alcoholic", ...). */
    static final List<String> NOT_ALCOHOLIC_PHRASES = List.of(
            "non-alcoholic", "non alcoholic", "nonalcoholic", "alcohol-free", "alcohol free", "virgin", "mocktail",
            "zero proof", "root beer", "ginger beer", "iron beer", "birch beer",
            // "Butter Beer" and descriptions like "rum flavored syrup" are not alcohol
            "butter beer", "butterbeer", "flavor", "flavored", "flavour", "flavoured", "syrup");


    /**
     * what to do with an item in an UNKNOWN category when its name has no drink or food word.
     * true  = keep it (right for drink-only menus full of signature names like "Waikiki" or "The Legend").
     * false = drop it (safer for mixed food + drink menus). Items with a food word are dropped either way.
     */
    static final boolean KEEP_UNKNOWN_ITEMS = true;


    // ---------------------------------------------------------------------------------------
    // The logic Part, don't edit this part
    // ---------------------------------------------------------------------------------------


    enum Kind { DRINK, FOOD, UNKNOWN }


    private static final Pattern DRINK_RE = compile(DRINK_WORDS);
    private static final Pattern FOOD_RE = compile(FOOD_WORDS);
    private static final Pattern GENERIC_RE = compile(GENERIC_CATEGORY_WORDS);
    private static final Pattern ALCOHOL_RE = compile(ALCOHOL_WORDS);
    private static final Pattern NOT_ALCOHOLIC_RE = compile(NOT_ALCOHOLIC_PHRASES);


    /** Builds one whole-word, case-insensitive pattern from a word list. */
    private static Pattern compile(List<String> words) {
        String body = words.stream()
                .map(w -> Arrays.stream(w.split(" ")).map(Pattern::quote).collect(Collectors.joining("\\s+")))
                .collect(Collectors.joining("|"));
        return Pattern.compile("(?iU)(?<![\\p{L}\\p{N}])(?:" + body + ")(?![\\p{L}\\p{N}])");
    }


    static Kind categoryKind(String category) {
        boolean drink = DRINK_RE.matcher(category).find();
        boolean food = FOOD_RE.matcher(category).find();
        return drink && !food ? Kind.DRINK : food && !drink ? Kind.FOOD : Kind.UNKNOWN;
    }


    /** A mixed list like "FEATURED ITEMS" or "Menu" (not a real category such as "Hot Coffee"). */
    static boolean isGenericCategory(String category) {
        return category.isBlank() || (categoryKind(category) == Kind.UNKNOWN && GENERIC_RE.matcher(category).find());
    }


    static Kind itemKind(String name) {
        String last = lastWord(name);
        if (!last.isEmpty()) {
            if (DRINK_RE.matcher(last).find()) return Kind.DRINK;   // "Pumpkin Pie Latte" -> latte
            if (FOOD_RE.matcher(last).find()) return Kind.FOOD;     // "Cinnamon Coffee Cake" -> cake
        }
        boolean drink = DRINK_RE.matcher(name).find();
        boolean food = FOOD_RE.matcher(name).find();
        return drink && !food ? Kind.DRINK : food && !drink ? Kind.FOOD : Kind.UNKNOWN;
    }


    /** Last word of the name, ignoring anything in (parentheses) and symbols like the registered mark. */
    private static String lastWord(String name) {
        String n = name.replaceAll("\\([^)]*\\)", " ").replaceAll("[^\\p{L}\\s'-]", " ").trim();
        if (n.isEmpty()) return "";
        String[] parts = n.split("\\s+");
        return parts[parts.length - 1].toLowerCase(Locale.ROOT);
    }


    static boolean isAlcoholic(Drink d) {
        String text = d.name + " " + d.description;
        return ALCOHOL_RE.matcher(text).find() && !NOT_ALCOHOLIC_RE.matcher(text).find();
    }


    /** True if this looks like a non-alcoholic drink. */
    static boolean keep(Drink d) {
        // A brewed cup at a café is a drink even when its name is also used for coffee beans.
        if (d.category.equalsIgnoreCase("Drip Coffee") && d.name.equalsIgnoreCase("Single Origin"))
            return !isAlcoholic(d);
        // A topping sold separately is not a prepared drink, even if its name mentions boba or coffee.
        if (d.name.toLowerCase(Locale.ROOT).contains("on the side")) return false;
        // This Toast menu explicitly lists these dessert-named beverages in its Drinks section.
        if (d.url != null && d.url.startsWith("https://bouncebobalounge.toast.site/menu/")
                && d.category.equalsIgnoreCase("Drinks")
                && (d.name.equalsIgnoreCase("Mango Sticky Rice")
                    || d.name.equalsIgnoreCase("Frozen Flan"))) return !isAlcoholic(d);
        // Qwench's own menu identifies the items under Blends and Juices as drinks.
        // Names such as "Matcha Greens" and "Cucumber Chill" otherwise resemble food.
        if (d.url != null
                && d.url.matches("(?i)^https?://(?:www\\.)?qwenchjuice\\.com/menu/[^?#]+/?$")
                && (d.category.equalsIgnoreCase("Blends")
                    || d.category.equalsIgnoreCase("Juices"))) {
            return !isAlcoholic(d);
        }
        Kind category = categoryKind(d.category);
        Kind item = itemKind(d.name);
        // A Frosty Milk with pudding is still a prepared drink. Keep this narrow:
        // a standalone milk pudding dessert must not pass this rule.
        if (category == Kind.DRINK && item == Kind.FOOD
                && d.category.equalsIgnoreCase("Frosty Milk")
                && d.name.matches("(?i)^#?\\d*\\s*frosty milk\\b.*")) item = Kind.DRINK;
        // On drink menus, "with pudding" describes a topping, not a pudding dessert.
        if (category == Kind.DRINK && item == Kind.FOOD
                && d.name.matches("(?i).*\\b(?:w/\\s*|with\\s+)pudding\\b.*")
                && DRINK_RE.matcher(d.name).find()) item = Kind.DRINK;
        boolean drink = switch (category) {
            case DRINK -> item != Kind.FOOD;
            case FOOD -> item == Kind.DRINK;
            default -> item == Kind.DRINK || (item == Kind.UNKNOWN && KEEP_UNKNOWN_ITEMS);
        };
        return drink && !isAlcoholic(d);
    }
}
