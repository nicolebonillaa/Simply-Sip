# Menu research tool

This Maven project runs the local menu scraper separately from the Spring Boot API.
It uses Jsoup and Playwright. It does not start the API or import data into MySQL.

From the repository root, run:

```bash
cd tools/scraper
./mvnw test
./mvnw -q compile exec:java
```

The entry point is `com.simplysip.scraper.Main`. It asks for a café name and
menu URL. It writes generated CSVs and optional debug files under
`tools/scraper/output/` (ignored by Git). Review every generated row and its
source before copying any CSV into
`backend/src/main/resources/import/scraped/`. The backend's CSV import is a
separate, explicitly enabled step.

The local `mvnw` script reuses the Maven wrapper in `backend/`, so no separate
global Maven installation is needed. Browser-backed scraping may require
installing Playwright's Chromium browser on the development machine.
