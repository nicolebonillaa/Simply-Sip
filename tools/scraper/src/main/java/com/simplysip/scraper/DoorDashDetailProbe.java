package com.simplysip.scraper;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitUntilState;

import java.nio.file.Files;
import java.nio.file.Path;

/** Opens one DoorDash menu card and saves its detail panel for inspection. */
public final class DoorDashDetailProbe {
    private DoorDashDetailProbe() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("Usage: DoorDashDetailProbe <menu URL> <exact visible drink name>");
            System.exit(2);
        }
        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch(
                    new BrowserType.LaunchOptions().setHeadless(true));
            try {
                Page page = browser.newContext(new Browser.NewContextOptions()
                        .setUserAgent(Main.USER_AGENT)).newPage();
                page.navigate(args[0], new Page.NavigateOptions()
                        .setTimeout(45_000).setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
                System.out.println("Loaded " + page.url() + " (" + page.title() + ")");
                try {
                    page.waitForLoadState(LoadState.NETWORKIDLE,
                            new Page.WaitForLoadStateOptions().setTimeout(15_000));
                } catch (TimeoutError ignored) {
                    // Some ordering pages continuously request data.
                }
                page.evaluate("""
                        async () => {
                          const pause = ms => new Promise(resolve => setTimeout(resolve, ms));
                          for (let y = 0; y < Math.min(document.body.scrollHeight, 12000); y += 700) {
                            window.scrollTo(0, y);
                            await pause(150);
                          }
                          window.scrollTo(0, 0);
                        }
                        """);
                page.waitForTimeout(1_500);

                boolean opened = false;
                String problem = "";
                try {
                    // This is the exact accessible card label in the captured House Roots menu.
                    Locator card = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                            new Page.GetByRoleOptions().setName(args[1]).setExact(true));
                    card.first().waitFor(new Locator.WaitForOptions().setTimeout(10_000));
                    card.first().click(new Locator.ClickOptions().setTimeout(10_000));
                    page.waitForTimeout(1_500);
                    opened = page.locator("[role='dialog']").count() > 0;
                } catch (TimeoutError error) {
                    problem = "Card did not appear or could not be clicked: " + error.getMessage();
                } finally {
                    Locator dialog = page.locator("[role='dialog']");
                    String visible = opened && dialog.last().isVisible()
                            ? dialog.last().innerText() : page.locator("body").innerText();
                    Path directory = Path.of("output");
                    Files.createDirectories(directory);
                    Files.writeString(directory.resolve("doordash-item-detail.html"), page.content());
                    Files.writeString(directory.resolve("doordash-item-detail.txt"),
                            "URL: " + page.url() + "\nTITLE: " + page.title()
                                    + "\nDIALOG FOUND: " + opened + "\n" + problem + "\n\n" + visible);
                    System.out.println("Dialog found: " + opened);
                    System.out.println("Saved output/doordash-item-detail.html and output/doordash-item-detail.txt");
                }
            } finally {
                browser.close();
            }
        }
    }
}
