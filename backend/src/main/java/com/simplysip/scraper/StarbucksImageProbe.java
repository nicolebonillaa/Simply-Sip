package com.simplysip.scraper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class StarbucksImageProbe {

    private static final String BASE = "https://www.starbucks.com";

    private static final List<String> PAGES = List.of(
            "/menu/the-latest/trending",
            "/menu/the-latest/holiday-classics",
            "/menu/coffee-espresso/hot-coffee-espresso",
            "/menu/coffee-espresso/cold-coffee-espresso",
            "/menu/protein/protein-beverages",
            "/menu/tea/chai",
            "/menu/tea/matcha",
            "/menu/tea/hot-tea",
            "/menu/tea/iced-tea",
            "/menu/refreshment/refreshers",
            "/menu/refreshment/energy-refreshers",
            "/menu/frappuccino-blended-beverage/coffee-frappuccino",
            "/menu/frappuccino-blended-beverage/creme-frappuccino",
            "/menu/other-sips/hot-chocolate-lemonade-more",
            "/menu/other-sips/bottled-beverages");

    // Runs inside the page. Per tile: link, name, and the first real (non-placeholder) photo.
    private static final String JS = """
            () => JSON.stringify([...document.querySelectorAll('li[data-e2e="tile"]')].map(li => {
              const a = li.querySelector('a[href*="/menu/product/"]');
              const img = [...li.querySelectorAll('img')]
                .find(i => i.src && !i.src.includes('product-placeholder'));
              return {
                href: a ? a.getAttribute('href') : '',
                name: a ? (a.getAttribute('data-e2e') || '') : '',
                img: img ? img.src : ''
              };
            }))
            """;

    public static void main(String[] args) throws Exception {
        Map<String, String[]> byProduct = new LinkedHashMap<>();
        ObjectMapper mapper = new ObjectMapper();

        try (Playwright playwright = Playwright.create();
             Browser browser = playwright.chromium().launch()) {
            Page page = browser.newPage();
            for (String path : PAGES) {
                System.out.println("loading " + path);
                page.navigate(BASE + path);
                page.waitForTimeout(3000);
                for (int i = 0; i < 6; i++) {            // scroll so lazy images load
                    page.evaluate("window.scrollTo(0, document.body.scrollHeight)");
                    page.waitForTimeout(700);
                }
                JsonNode tiles = mapper.readTree((String) page.evaluate(JS));
                int withImage = 0;
                for (JsonNode t : tiles) {
                    String href = t.path("href").asText("");
                    if (href.isBlank()) continue;
                    String img = t.path("img").asText("");
                    if (!img.isBlank()) withImage++;
                    String[] old = byProduct.get(href);
                    if (old == null || (old[1].isBlank() && !img.isBlank())) {
                        byProduct.put(href, new String[]{t.path("name").asText(""), img});
                    }
                }
                System.out.println("  " + tiles.size() + " tiles, " + withImage + " with a photo");
                page.waitForTimeout(5000);               // be polite: 5 seconds between pages
            }
        }

        StringBuilder csv = new StringBuilder("product_url,drink,image_url\n");
        for (Map.Entry<String, String[]> e : byProduct.entrySet()) {
            csv.append(q(BASE + e.getKey())).append(',')
               .append(q(e.getValue()[0])).append(',')
               .append(q(e.getValue()[1])).append('\n');
        }
        Path out = Path.of("output", "starbucks-images.csv");
        Files.createDirectories(out.getParent());
        Files.writeString(out, csv.toString(), StandardCharsets.UTF_8);
        System.out.println("Saved " + out + " (" + byProduct.size() + " products)");
    }

    private static String q(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}