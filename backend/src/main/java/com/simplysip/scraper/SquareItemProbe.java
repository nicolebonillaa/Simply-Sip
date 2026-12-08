package com.simplysip.scraper;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.WaitUntilState;

import java.nio.file.Files;
import java.nio.file.Path;

/** Saves one Square product page so its option groups can be inspected. */
public final class SquareItemProbe {
    private SquareItemProbe() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: SquareItemProbe <product URL>");
            System.exit(2);
        }
        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch();
            try {
                Page page = browser.newContext(new Browser.NewContextOptions()
                        .setUserAgent(Main.USER_AGENT)).newPage();
                page.navigate(args[0], new Page.NavigateOptions()
                        .setTimeout(45_000).setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
                page.waitForTimeout(5_000);
                Path dir = Path.of("output");
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("square-item.html"), page.content());
                Files.writeString(dir.resolve("square-item.txt"), page.locator("body").innerText());
                System.out.println("Saved output/square-item.html and output/square-item.txt");
            } finally {
                browser.close();
            }
        }
    }
}