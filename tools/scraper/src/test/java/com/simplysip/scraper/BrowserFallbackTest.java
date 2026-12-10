package com.simplysip.scraper;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BrowserFallbackTest {
    @Test
    void recognizesAccessChecksBeforeWritingCsv() {
        assertTrue(Main.isAccessChallenge(Jsoup.parse("<title>Access Denied</title>")));
        assertTrue(Main.isAccessChallenge(Jsoup.parse("<p>Select all images with a bus</p>")));
        assertFalse(Main.isAccessChallenge(Jsoup.parse("<h1>Milk Tea</h1><p>$5.50</p>")));
    }
}
