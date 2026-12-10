package com.simplysip.service;

import com.simplysip.config.ImportProperties;
import com.simplysip.model.Location;
import com.simplysip.repository.DrinkRepository;
import com.simplysip.repository.DrinkSizeRepository;
import com.simplysip.service.CsvDrinkImportService.FileReport;
import com.simplysip.service.CsvDrinkImportService.ImportSummary;
import com.simplysip.service.CsvDrinkImportService.PreparedRow;
import com.simplysip.service.CsvDrinkImportService.RawRow;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CsvDrinkImportServiceTest {

    @Test
    @DisplayName("Contradictory nutrition is rejected before drink or size writes")
    void impossibleNutritionDoesNotWriteToRepositories() {
        for (RawRow row : List.of(
                nutritionRow("100", "15", "20", "15"), // fat alone exceeds calories
                nutritionRow("100", "1", "20", "23"),  // sugar exceeds carbs beyond rounding
                nutritionRow("100", "-1", "20", "15"))) {
            DrinkRepository drinks = mock(DrinkRepository.class);
            DrinkSizeRepository sizes = mock(DrinkSizeRepository.class);
            CsvDrinkImportService service = new CsvDrinkImportService(
                    new ImportProperties(), null, drinks, sizes, null, null);
            ImportSummary summary = new ImportSummary();
            FileReport report = new FileReport("test.csv");
            Location location = new Location();
            location.setLatitude(34.0);
            location.setLongitude(-118.0);

            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> service.importPreparedRow(new PreparedRow(row, null),
                            Map.of("test cafe", location), Map.of(), Map.of(), summary, report));

            assertTrue(error.getMessage().contains("Matcha"));
            assertTrue(error.getMessage().contains("Large"));
            assertEquals(1, summary.qualityFlags);
            verifyNoInteractions(drinks, sizes);
        }
    }

    @Test
    @DisplayName("A two-gram sugar/carbohydrate rounding difference still imports")
    void roundedNutritionStillImports() {
        DrinkRepository drinks = mock(DrinkRepository.class);
        DrinkSizeRepository sizes = mock(DrinkSizeRepository.class);
        when(drinks.findByLocationAndNameIgnoreCase(any(), any())).thenReturn(Optional.empty());
        when(drinks.save(any())).thenAnswer(call -> call.getArgument(0));
        when(sizes.findByDrinkAndSizeNameAndVariantLabel(any(), any(), nullable(String.class)))
                .thenReturn(Optional.empty());
        when(sizes.save(any())).thenAnswer(call -> call.getArgument(0));
        CsvDrinkImportService service = new CsvDrinkImportService(
                new ImportProperties(), null, drinks, sizes, null, null);
        Location location = new Location();
        location.setLatitude(34.0);
        location.setLongitude(-118.0);
        ImportSummary summary = new ImportSummary();

        service.importPreparedRow(new PreparedRow(nutritionRow("100", "1", "20", "22"), null),
                Map.of("test cafe", location), Map.of(), Map.of(), summary, new FileReport("test.csv"));

        assertEquals(0, summary.qualityFlags);
        verify(drinks).save(any());
        verify(sizes).save(any());
    }

    @Test
    @DisplayName("Blank size becomes Standard; single-row size keeps null variantLabel")
    void blankSizeBecomesStandardAndSingleRowHasNullVariant() {
        RawRow row = row(2, "Dunkin'", "Coffee", "cold brew", "", "Default");
        CsvDrinkImportService service = newService();
        ImportSummary summary = new ImportSummary();
        FileReport report = new FileReport("dunkin.csv");

        List<PreparedRow> prepared = service.prepareRows(List.of(row), summary, report);

        assertEquals(1, prepared.size());
        assertNull(prepared.get(0).variantLabel);
        assertEquals("standard", row.sizeGroupKey().split("\\|")[2]);
    }

    @Test
    @DisplayName("Multiple rows for same cafe/drink/size get variantLabel from description")
    void multiRowSizeGetsVariantFromDescription() {
        List<RawRow> rows = List.of(
                row(2, "shake smart", "Smoothie", "PB Fit", "20 oz", "Nonfat milk + no sweetener"),
                row(3, "shake smart", "Smoothie", "PB Fit", "20 oz", "Whole milk + agave"),
                row(4, "shake smart", "Smoothie", "PB Fit", "20 oz", "Almond milk + stevia"));
        CsvDrinkImportService service = newService();
        ImportSummary summary = new ImportSummary();
        FileReport report = new FileReport("shake-smart.csv");

        List<PreparedRow> prepared = service.prepareRows(rows, summary, report);

        assertEquals(3, prepared.size());
        assertEquals("Nonfat milk + no sweetener", prepared.get(0).variantLabel);
        assertEquals("Whole milk + agave", prepared.get(1).variantLabel);
        assertEquals("Almond milk + stevia", prepared.get(2).variantLabel);
    }

    @Test
    @DisplayName("Exact duplicate rows keep one and log the rest")
    void exactDuplicateRowsAreSkipped() {
        RawRow first = row(2, "Dunkin'", "Coffee", "cold brew", "Standard", "Brew");
        RawRow dup = row(3, "Dunkin'", "Coffee", "cold brew", "Standard", "Brew");
        CsvDrinkImportService service = newService();
        ImportSummary summary = new ImportSummary();
        FileReport report = new FileReport("dunkin.csv");

        List<PreparedRow> prepared = service.prepareRows(List.of(first, dup), summary, report);

        assertEquals(1, prepared.size());
        assertEquals(1, summary.duplicatesSkipped);
        assertTrue(report.skipReasons.keySet().stream().anyMatch(r -> r.contains("exact duplicate")));
    }

    @Test
    @DisplayName("Colliding cafe/drink/size/variant keeps the first row")
    void collidingVariantKeepsFirst() {
        // Different calories so not an exact-field duplicate, but same variant label
        RawRow a = new RawRow(
                2, "Cafe", "Tea", "Matcha", "16 oz", "16", "4.00",
                "100", null, null, null, null, null, null, null,
                "none", "Oat milk", "https://ex.com/a", null, null);
        RawRow b = new RawRow(
                3, "Cafe", "Tea", "Matcha", "16 oz", "16", "4.00",
                "120", null, null, null, null, null, null, null,
                "none", "Oat milk", "https://ex.com/a", null, null);
        CsvDrinkImportService service = newService();
        ImportSummary summary = new ImportSummary();
        FileReport report = new FileReport("test.csv");

        List<PreparedRow> prepared = service.prepareRows(List.of(a, b), summary, report);

        assertEquals(1, prepared.size());
        assertEquals(1, summary.duplicatesSkipped);
        assertTrue(report.skipReasons.keySet().stream()
                .anyMatch(r -> r.contains("duplicate cafe/drink/size/variant")));
    }

    @Test
    @DisplayName("All-lowercase names and categories are title-cased; brand symbols preserved")
    void lowercaseNamesTitleCasedAndSymbolsPreserved() {
        assertEquals("Caribbean Passion", CsvDrinkImportService.titleCaseIfAllLower("caribbean passion"));
        assertEquals("Smoothie", CsvDrinkImportService.titleCaseIfAllLower("smoothie"));
        assertEquals("Ice Blended® Mocha", CsvDrinkImportService.titleCaseIfAllLower("Ice Blended® Mocha"));
        assertEquals("Chai Tea Latte™", CsvDrinkImportService.titleCaseIfAllLower("Chai Tea Latte™"));
        assertEquals("Café Con Leche", CsvDrinkImportService.titleCaseIfAllLower("café con leche"));
    }

    @Test
    @DisplayName("Blank / unknown / N/A clean to null")
    void cleanStringRules() {
        assertNull(CsvDrinkImportService.cleanString(""));
        assertNull(CsvDrinkImportService.cleanString("  "));
        assertNull(CsvDrinkImportService.cleanString("unknown"));
        assertNull(CsvDrinkImportService.cleanString("N/A"));
        assertEquals("oat", CsvDrinkImportService.cleanString(" oat "));
    }

    private static CsvDrinkImportService newService() {
        return new CsvDrinkImportService(null, null, null, null, null, null);
    }

    private static RawRow nutritionRow(String calories, String fat, String carbs, String sugar) {
        return new RawRow(
                2, "Test Cafe", "Shakes", "Matcha", "Large", "21", "8.25",
                calories, fat, null, null, carbs, sugar, null, null,
                "none", "Oat milk", null, null, null);
    }

    private static RawRow row(
            long number,
            String cafe,
            String category,
            String drink,
            String size,
            String description) {
        return new RawRow(
                number,
                cafe,
                category,
                drink,
                size,
                "16",
                "4.00",
                "100",
                "1",
                "0",
                "10",
                "20",
                "15",
                "2",
                "0",
                "none",
                description,
                "https://example.com/x",
                "https://cdn.example.com/x.jpg",
                null);
    }
}
