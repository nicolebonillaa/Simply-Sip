package com.simplysip.scraper;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitUntilState;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Saves one opened menu item so its size and milk controls can be inspected. */
public final class ItemDetailProbe {
    private ItemDetailProbe() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("Usage: ItemDetailProbe <menu URL> <exact drink name>");
            System.exit(2);
        }
        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch(
                    new BrowserType.LaunchOptions().setHeadless(true));
            try {
                Page page = browser.newPage();
                page.navigate(args[0], new Page.NavigateOptions()
                        .setTimeout(45_000).setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
                Locator titles = page.locator("[data-testid='MenuCard.Title']");
                titles.first().waitFor(new Locator.WaitForOptions().setTimeout(20_000));
                List<String> names = titles.allTextContents();
                int match = -1;
                for (int i = 0; i < names.size(); i++) {
                    if (names.get(i).trim().equalsIgnoreCase(args[1].trim())) match = i;
                }
                if (match < 0) throw new IllegalArgumentException("No exact menu card for: " + args[1]);
                titles.nth(match).locator("xpath=ancestor::*[@data-testid='MenuCard'][1]")
                        .click(new Locator.ClickOptions().setTimeout(10_000));
                page.waitForTimeout(1_000);
                Locator dialog = page.locator("[role='dialog']");
                if (dialog.count() == 0) throw new IllegalStateException("No item dialog opened");
                String opened = dialog.last().locator("[data-testid='CatalogModal.ItemDetail.Title']").innerText().trim();
                if (!opened.equalsIgnoreCase(args[1].trim())) {
                    throw new IllegalStateException("Expected " + args[1] + " but opened " + opened);
                }
                Path html = Path.of("output", "item-detail-probe.html");
                Path text = Path.of("output", "item-detail-probe.txt");
                Files.createDirectories(html.getParent());
                Files.writeString(html, page.content());
                Files.writeString(text, dialog.last().innerText());
                System.out.println("Saved " + html + " and " + text);
                System.out.println("Opened item: " + opened);
            } finally {
                browser.close();
            }
        }
    }
}
