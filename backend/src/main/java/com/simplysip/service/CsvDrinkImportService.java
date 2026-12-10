package com.simplysip.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simplysip.config.ImportProperties;
import com.simplysip.model.Allergen;
import com.simplysip.model.Drink;
import com.simplysip.model.DrinkSize;
import com.simplysip.model.Location;
import com.simplysip.model.NutritionFacts;
import com.simplysip.repository.AllergenRepository;
import com.simplysip.repository.DrinkRepository;
import com.simplysip.repository.DrinkSizeRepository;
import com.simplysip.repository.LocationRepository;
import com.simplysip.util.CsvEncodingDetector;
import com.simplysip.util.ImageUrlNormalizer;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CsvDrinkImportService {

    private static final Logger log = LoggerFactory.getLogger(CsvDrinkImportService.class);

    private static final List<String> ROW_FIELDS = List.of(
            "cafe", "category", "drink", "size", "ounces", "price_usd",
            "calories", "total_fat_g", "cholesterol_mg", "sodium_mg", "carbs_g",
            "sugars_g", "protein_g", "caffeine_mg", "allergens", "description",
            "url", "image_url", "drink_image_url");

    private final ImportProperties importProperties;
    private final LocationRepository locationRepository;
    private final DrinkRepository drinkRepository;
    private final DrinkSizeRepository drinkSizeRepository;
    private final AllergenRepository allergenRepository;
    private final ObjectMapper objectMapper;

    public CsvDrinkImportService(
            ImportProperties importProperties,
            LocationRepository locationRepository,
            DrinkRepository drinkRepository,
            DrinkSizeRepository drinkSizeRepository,
            AllergenRepository allergenRepository,
            ObjectMapper objectMapper) {
        this.importProperties = importProperties;
        this.locationRepository = locationRepository;
        this.drinkRepository = drinkRepository;
        this.drinkSizeRepository = drinkSizeRepository;
        this.allergenRepository = allergenRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ImportSummary importAll() {
        ImportSummary summary = new ImportSummary();
        Map<String, Location> locationsByCafe = loadLocations(summary);
        Map<String, Allergen> allergenCache = new HashMap<>();
        Map<String, String> firstImageByDrinkKey = new HashMap<>();

        List<Resource> csvFiles = listCsvResources();
        if (csvFiles.isEmpty()) {
            log.warn("No CSV files found under classpath:{}/*.csv", importProperties.getFolder());
            return summary;
        }

        for (Resource resource : csvFiles) {
            FileReport fileReport = new FileReport(resourceFilename(resource));
            try {
                importFile(resource, locationsByCafe, allergenCache, firstImageByDrinkKey, summary, fileReport);
            } catch (Exception ex) {
                fileReport.fileError = ex.getMessage();
                summary.skippedReasons.merge(
                        "failed file " + fileReport.filename + ": " + ex.getMessage(), 1, Integer::sum);
                log.error("Skipping CSV file {}: {}", fileReport.filename, ex.getMessage());
            }
            summary.fileReports.add(fileReport);
            logFileReport(fileReport);
        }

        logCafeQualityReports(summary);

        log.info(
                "CSV import TOTAL: files={}, rowsRead={}, drinksCreated={}, drinksUpdated={}, sizesCreated={}, sizesUpdated={}, locationsCreated={}, skipped={}, duplicates={}, imagesSet={}, imagesUpdated={}, imagesMissing={}, invalidUrls={}, qualityFlags={}",
                summary.fileReports.size(),
                summary.rowsRead,
                summary.drinksCreated,
                summary.drinksUpdated,
                summary.sizesCreated,
                summary.sizesUpdated,
                summary.locationsCreated,
                summary.skipped,
                summary.duplicatesSkipped,
                summary.imagesSet,
                summary.imagesUpdated,
                summary.imagesMissing,
                summary.invalidUrls,
                summary.qualityFlags);
        summary.skippedReasons.forEach((reason, count) ->
                log.info("  skipped reason ({}x): {}", count, reason));
        return summary;
    }

    private void importFile(
            Resource resource,
            Map<String, Location> locationsByCafe,
            Map<String, Allergen> allergenCache,
            Map<String, String> firstImageByDrinkKey,
            ImportSummary summary,
            FileReport fileReport) throws Exception {
        byte[] bytes = resource.getInputStream().readAllBytes();
        CsvEncodingDetector.DecodeResult decoded = CsvEncodingDetector.decode(bytes);
        fileReport.charset = decoded.charset().name();
        if (decoded.usedFallback()) {
            log.info(
                    "CSV [{}] is not valid UTF-8; decoded as {}",
                    fileReport.filename,
                    decoded.charset().displayName());
        }

        try (StringReader reader = new StringReader(decoded.text());
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreEmptyLines(true)
                     .setTrim(true)
                     .setAllowMissingColumnNames(true)
                     .setAllowDuplicateHeaderNames(true)
                     .build()
                     .parse(reader)) {
            Map<String, String> headerAliases = trimHeaderMap(parser.getHeaderMap());
            List<RawRow> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                summary.rowsRead++;
                fileReport.rowsRead++;
                rows.add(RawRow.from(record, headerAliases));
            }

            List<PreparedRow> prepared = prepareRows(rows, summary, fileReport);
            for (PreparedRow row : prepared) {
                try {
                    importPreparedRow(
                            row,
                            locationsByCafe,
                            allergenCache,
                            firstImageByDrinkKey,
                            summary,
                            fileReport);
                } catch (Exception ex) {
                    summary.skipped++;
                    fileReport.rowsSkipped++;
                    String reason = "row " + row.row.recordNumber + ": " + ex.getMessage();
                    summary.skippedReasons.merge(reason, 1, Integer::sum);
                    fileReport.skipReasons.merge(reason, 1, Integer::sum);
                    log.warn("Skipping CSV row in {}: {}", fileReport.filename, reason);
                }
            }
        }
    }

    /**
     * Deduplicate identical rows, assign variant labels for multi-row size groups,
     * and drop collisions on (cafe, drink, size, variant).
     */
    List<PreparedRow> prepareRows(List<RawRow> rows, ImportSummary summary, FileReport fileReport) {
        List<RawRow> unique = new ArrayList<>();
        Set<String> seenFingerprints = new HashSet<>();
        for (RawRow row : rows) {
            String fingerprint = row.fingerprint();
            if (!seenFingerprints.add(fingerprint)) {
                summary.duplicatesSkipped++;
                fileReport.duplicatesSkipped++;
                String reason = "row " + row.recordNumber + ": exact duplicate of an earlier row";
                summary.skippedReasons.merge(reason, 1, Integer::sum);
                fileReport.skipReasons.merge(reason, 1, Integer::sum);
                log.info("Skipping duplicate CSV row in {}: {}", fileReport.filename, reason);
                continue;
            }
            unique.add(row);
        }

        Map<String, Long> groupCounts = unique.stream()
                .collect(Collectors.groupingBy(RawRow::sizeGroupKey, Collectors.counting()));

        List<PreparedRow> prepared = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();
        for (RawRow row : unique) {
            boolean multiVariant = groupCounts.getOrDefault(row.sizeGroupKey(), 0L) > 1L;
            String variantLabel = null;
            if (multiVariant) {
                variantLabel = cleanString(row.description);
                if (variantLabel == null) {
                    variantLabel = "Variant " + row.recordNumber;
                }
            }
            String uniqueKey = row.sizeGroupKey() + "|" + (variantLabel == null
                    ? ""
                    : variantLabel.toLowerCase(Locale.ROOT));
            if (!seenKeys.add(uniqueKey)) {
                summary.duplicatesSkipped++;
                fileReport.duplicatesSkipped++;
                String reason = "row " + row.recordNumber
                        + ": duplicate cafe/drink/size/variant — keeping first";
                summary.skippedReasons.merge(reason, 1, Integer::sum);
                fileReport.skipReasons.merge(reason, 1, Integer::sum);
                log.info("Skipping colliding CSV row in {}: {}", fileReport.filename, reason);
                continue;
            }
            prepared.add(new PreparedRow(row, variantLabel));
        }
        return prepared;
    }

    void importPreparedRow(
            PreparedRow prepared,
            Map<String, Location> locationsByCafe,
            Map<String, Allergen> allergenCache,
            Map<String, String> firstImageByDrinkKey,
            ImportSummary summary,
            FileReport fileReport) {
        RawRow record = prepared.row;
        String cafeRaw = cleanString(record.cafe);
        String drinkRaw = cleanString(record.drink);
        if (drinkRaw == null) {
            throw new IllegalArgumentException("missing drink name");
        }
        String cafe = importProperties.canonicalCafeName(cafeRaw);
        if (cafe == null) {
            throw new IllegalArgumentException("missing cafe");
        }
        Location location = locationsByCafe.get(cafe.toLowerCase(Locale.ROOT));
        if (location == null) {
            throw new IllegalArgumentException(
                    "no location entry for cafe '" + cafe + "' (raw='" + cafeRaw + "') — add it to locations.json");
        }
        if (location.getLatitude() == null || location.getLongitude() == null) {
            log.warn(
                    "Importing drinks for '{}' without coordinates — will not appear in nearby results",
                    cafe);
            fileReport.missingCoordinates = true;
        }

        String drinkName = titleCaseIfAllLower(drinkRaw);
        String category = titleCaseIfAllLower(cleanString(record.category));
        String description = cleanString(record.description);
        String sourceUrl = cleanString(record.url);
        String sizeRaw = cleanString(record.size);
        String sizeName = sizeRaw == null ? "Standard" : sizeRaw;
        Double ounces = parseDouble(record.ounces);
        BigDecimal price = parseDecimal(record.priceUsd);

        Integer calories = parseInteger(record.calories);
        Double totalFatG = parseDouble(record.totalFatG);
        Double cholesterolMg = parseDouble(record.cholesterolMg);
        Double sodiumMg = parseDouble(record.sodiumMg);
        Double carbsG = parseDouble(record.carbsG);
        Double sugarsG = parseDouble(record.sugarsG);
        Double proteinG = parseDouble(record.proteinG);
        Double caffeineMg = parseDouble(record.caffeineMg);

        rejectImpossibleValues(
                drinkName,
                cafe,
                sizeName,
                calories,
                totalFatG,
                cholesterolMg,
                sodiumMg,
                carbsG,
                sugarsG,
                proteinG,
                caffeineMg,
                ounces,
                price,
                summary,
                fileReport);

        String rawImage = firstNonBlank(record.imageUrl, record.drinkImageUrl);
        String normalizedImage = resolveImageUrl(rawImage, summary, fileReport);

        boolean nutritionEmpty = calories == null && totalFatG == null && cholesterolMg == null
                && sodiumMg == null && carbsG == null && sugarsG == null && proteinG == null && caffeineMg == null;

        if (nutritionEmpty) {
            String note = "no nutrition for '" + drinkName + "' / size '" + sizeName + "'";
            fileReport.drinksMissingNutrition.add(drinkName);
            summary.cafeReports
                    .computeIfAbsent(cafe, CafeReport::new)
                    .missingNutrition++;
            log.warn("Drink '{}' at '{}' {}", drinkName, cafe, note);
        }

        AllergenParse allergenParse = parseAllergens(record.allergens, allergenCache);

        Drink drink = drinkRepository.findByLocationAndNameIgnoreCase(location, drinkName).orElse(null);
        boolean createdDrink = drink == null;
        if (drink == null) {
            drink = new Drink();
            drink.setLocation(location);
            drink.setName(drinkName);
            summary.drinksCreated++;
            fileReport.drinksCreated++;
        } else {
            summary.drinksUpdated++;
            fileReport.drinksUpdated++;
        }

        if (createdDrink) {
            drink.setCategory(category);
            drink.setDescription(description);
            drink.setSourceUrl(sourceUrl);
        } else {
            if (isBlank(drink.getCategory()) && category != null) {
                drink.setCategory(category);
            }
            if (isBlank(drink.getDescription()) && description != null) {
                drink.setDescription(description);
            }
            if (isBlank(drink.getSourceUrl()) && sourceUrl != null) {
                drink.setSourceUrl(sourceUrl);
            }
        }

        String drinkKey = location.getId() + "|" + drinkName.toLowerCase(Locale.ROOT);
        applyDrinkImage(drink, drinkKey, normalizedImage, firstImageByDrinkKey, summary, fileReport);

        if (normalizedImage == null && isBlank(drink.getImageUrl())) {
            fileReport.drinksMissingImage.add(drinkName);
        }

        drink.setAllergensKnown(allergenParse.known);
        drink.setAllergens(new HashSet<>(allergenParse.allergens));

        Set<String> importedTags = parseList(record.tags);
        if (!importedTags.isEmpty()) {
            drink.setTags(importedTags);
        }
        Set<String> importedMilk = parseList(record.milkTypes);
        if (!importedMilk.isEmpty()) {
            drink.setMilkTypes(importedMilk);
        }
        Set<String> importedSyrups = parseList(record.syrupTypes);
        if (!importedSyrups.isEmpty()) {
            drink.setSyrupTypes(importedSyrups);
        }

        drink = drinkRepository.save(drink);

        String variantLabel = prepared.variantLabel;
        DrinkSize size = drinkSizeRepository
                .findByDrinkAndSizeNameAndVariantLabel(drink, sizeName, variantLabel)
                .orElse(null);
        if (size == null) {
            size = new DrinkSize();
            size.setDrink(drink);
            size.setSizeName(sizeName);
            size.setVariantLabel(variantLabel);
            summary.sizesCreated++;
            fileReport.sizesCreated++;
        } else {
            summary.sizesUpdated++;
            fileReport.sizesUpdated++;
        }
        size.setOunces(ounces);
        size.setPrice(price);

        if (nutritionEmpty) {
            size.setNutritionFacts(null);
        } else {
            NutritionFacts facts = size.getNutritionFacts();
            if (facts == null) {
                facts = new NutritionFacts();
            }
            facts.setCalories(calories);
            facts.setTotalFatG(totalFatG);
            facts.setCholesterolMg(cholesterolMg);
            facts.setSodiumMg(sodiumMg);
            facts.setCarbsG(carbsG);
            facts.setSugarsG(sugarsG);
            facts.setProteinG(proteinG);
            facts.setCaffeineMg(caffeineMg);
            size.setNutritionFacts(facts);
        }
        DrinkSize savedSize = drinkSizeRepository.save(size);

        if (createdDrink && drink.getSizes().stream().noneMatch(s ->
                s.getId() != null && s.getId().equals(savedSize.getId()))) {
            drink.addSize(savedSize);
        }
    }

    private void rejectImpossibleValues(
            String drinkName,
            String cafe,
            String sizeName,
            Integer calories,
            Double totalFatG,
            Double cholesterolMg,
            Double sodiumMg,
            Double carbsG,
            Double sugarsG,
            Double proteinG,
            Double caffeineMg,
            Double ounces,
            BigDecimal price,
            ImportSummary summary,
            FileReport fileReport) {
        List<String> flags = new ArrayList<>();
        if (isNegative(calories) || isNegative(totalFatG) || isNegative(cholesterolMg) || isNegative(sodiumMg)
                || isNegative(carbsG) || isNegative(sugarsG) || isNegative(proteinG) || isNegative(caffeineMg)
                || isNegative(ounces) || (price != null && price.signum() < 0)) {
            flags.add("negative nutrition/price/ounces");
        }
        if (calories != null && totalFatG != null && totalFatG * 9 > calories + 0.5) {
            String fatFlag = String.format(Locale.US, "fat_g*9 (%.1f) > calories (%d)", totalFatG * 9, calories);
            if ("Qwench".equalsIgnoreCase(cafe)) {
                fatFlag += " (Qwench fat values may be calories from fat — check source)";
            }
            flags.add(fatFlag);
            summary.cafeReports.computeIfAbsent(cafe, CafeReport::new).fatExceedsCalories++;
        }
        // Nutrition labels can round each field independently. A difference of
        // up to 2 g is kept; larger contradictions need source review.
        if (carbsG != null && sugarsG != null && sugarsG > carbsG + 2) {
            flags.add(String.format(Locale.US, "sugars_g (%.1f) > carbs_g (%.1f) by more than 2 g", sugarsG, carbsG));
        }
        if (flags.isEmpty()) {
            return;
        }
        String message = "Impossible values for '" + drinkName + "' / size '" + sizeName
                + "' at '" + cafe + "': " + String.join("; ", flags);
        summary.qualityFlags++;
        fileReport.qualityFlags.add(message);
        summary.cafeReports.computeIfAbsent(cafe, CafeReport::new).qualityFlags++;
        // The caller records the row number and skip count. This runs before
        // any drink, size, or allergen is saved.
        throw new IllegalArgumentException(message);
    }

    private static boolean isNegative(Number value) {
        return value != null && value.doubleValue() < 0;
    }

    private String resolveImageUrl(String rawImage, ImportSummary summary, FileReport fileReport) {
        String cleaned = cleanString(rawImage);
        if (cleaned == null) {
            summary.imagesMissing++;
            fileReport.imagesMissing++;
            return null;
        }
        String normalized = ImageUrlNormalizer.normalize(cleaned);
        if (normalized == null) {
            summary.invalidUrls++;
            summary.imagesMissing++;
            fileReport.invalidUrls++;
            fileReport.imagesMissing++;
            return null;
        }
        return normalized;
    }

    private void applyDrinkImage(
            Drink drink,
            String drinkKey,
            String normalizedImage,
            Map<String, String> firstImageByDrinkKey,
            ImportSummary summary,
            FileReport fileReport) {
        if (normalizedImage == null) {
            return;
        }
        String existingFirst = firstImageByDrinkKey.get(drinkKey);
        if (existingFirst != null) {
            if (!existingFirst.equals(normalizedImage)) {
                log.warn(
                        "Conflicting image URLs for drink key '{}'; keeping first '{}', ignoring '{}'",
                        drinkKey,
                        existingFirst,
                        normalizedImage);
            }
            return;
        }
        firstImageByDrinkKey.put(drinkKey, normalizedImage);

        String previous = drink.getImageUrl();
        if (isBlank(previous)) {
            drink.setImageUrl(normalizedImage);
            summary.imagesSet++;
            fileReport.imagesSet++;
        } else if (!previous.equals(normalizedImage)) {
            drink.setImageUrl(normalizedImage);
            summary.imagesUpdated++;
            fileReport.imagesUpdated++;
        } else {
            drink.setImageUrl(normalizedImage);
        }
    }

    private Map<String, Location> loadLocations(ImportSummary summary) {
        Map<String, Location> byCafe = new LinkedHashMap<>();
        try {
            org.springframework.core.io.ClassPathResource resource =
                    new org.springframework.core.io.ClassPathResource("data/locations.json");
            List<LocationSeed> seeds = objectMapper.readValue(
                    resource.getInputStream(), new TypeReference<List<LocationSeed>>() {});
            for (LocationSeed seed : seeds) {
                String cafe = seed.cafeName == null ? null : seed.cafeName.trim();
                if (cafe == null || cafe.isBlank()) {
                    continue;
                }
                Location location = locationRepository.findByCafeNameIgnoreCase(cafe).orElse(null);
                if (location == null) {
                    location = new Location();
                    location.setCafeName(cafe);
                    summary.locationsCreated++;
                }
                location.setLocationName(seed.locationName);
                location.setStreetAddress(seed.streetAddress);
                location.setCity(seed.city);
                location.setState(seed.state);
                location.setZip(seed.zip);
                location.setLatitude(seed.latitude);
                location.setLongitude(seed.longitude);
                location.setImageUrl(cleanString(seed.imageUrl));
                if (location.getLatitude() == null || location.getLongitude() == null) {
                    log.warn(
                            "Location '{}' has null coordinates (TODO: geocode) — will not appear in nearby results",
                            cafe);
                }
                location = locationRepository.save(location);
                byCafe.put(cafe.toLowerCase(Locale.ROOT), location);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load data/locations.json: " + ex.getMessage(), ex);
        }
        return byCafe;
    }

    private List<Resource> listCsvResources() {
        try {
            String folder = importProperties.getFolder();
            if (folder == null || folder.isBlank()) {
                folder = "import/scraped";
            }
            folder = folder.replaceAll("^/+", "").replaceAll("/+$", "");
            String pattern = "classpath*:" + folder + "/*.csv";
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources(pattern);
            return Arrays.stream(resources)
                    .filter(Resource::exists)
                    .sorted(Comparator.comparing(CsvDrinkImportService::resourceFilename, String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to list CSV import folder: " + ex.getMessage(), ex);
        }
    }

    private static String resourceFilename(Resource resource) {
        String name = resource.getFilename();
        return name == null ? resource.toString() : name;
    }

    private static void logFileReport(FileReport report) {
        log.info(
                "CSV file report [{}]: charset={}, rowsRead={}, drinksCreated={}, drinksUpdated={}, sizesCreated={}, sizesUpdated={}, rowsSkipped={}, duplicates={}, imagesSet={}, imagesUpdated={}, imagesMissing={}, invalidUrls={}, missingImageDrinks={}, missingNutritionDrinks={}, qualityFlags={}, missingCoordinates={}, fileError={}",
                report.filename,
                report.charset,
                report.rowsRead,
                report.drinksCreated,
                report.drinksUpdated,
                report.sizesCreated,
                report.sizesUpdated,
                report.rowsSkipped,
                report.duplicatesSkipped,
                report.imagesSet,
                report.imagesUpdated,
                report.imagesMissing,
                report.invalidUrls,
                report.drinksMissingImage.size(),
                report.drinksMissingNutrition.size(),
                report.qualityFlags.size(),
                report.missingCoordinates,
                report.fileError);
        report.skipReasons.forEach((reason, count) ->
                log.info("  [{}] skip ({}x): {}", report.filename, count, reason));
        report.qualityFlags.forEach(flag -> log.info("  [{}] quality: {}", report.filename, flag));
        if (!report.drinksMissingImage.isEmpty()) {
            log.info("  [{}] drinks with no image: {}", report.filename, report.drinksMissingImage);
        }
        if (!report.drinksMissingNutrition.isEmpty()) {
            log.info("  [{}] drinks with no nutrition: {}", report.filename, report.drinksMissingNutrition);
        }
    }

    private static void logCafeQualityReports(ImportSummary summary) {
        if (summary.cafeReports.isEmpty()) {
            return;
        }
        log.info("Per-cafe data-check report:");
        summary.cafeReports.values().stream()
                .sorted(Comparator.comparing(r -> r.cafe, String.CASE_INSENSITIVE_ORDER))
                .forEach(report -> log.info(
                        "  cafe='{}': qualityFlags={}, fatExceedsCalories={}, missingNutritionRows={}",
                        report.cafe,
                        report.qualityFlags,
                        report.fatExceedsCalories,
                        report.missingNutrition));
        CafeReport qwench = summary.cafeReports.get("Qwench");
        if (qwench != null && qwench.fatExceedsCalories > 0) {
            log.info(
                    "  note: Qwench fat_g values may be calories-from-fat (rows skipped pending review); count={}",
                    qwench.fatExceedsCalories);
        }
    }

    private AllergenParse parseAllergens(String raw, Map<String, Allergen> cache) {
        String cleaned = cleanString(raw);
        AllergenParse result = new AllergenParse();
        if (cleaned == null) {
            result.known = false;
            return result;
        }
        if ("none".equalsIgnoreCase(cleaned)) {
            result.known = true;
            return result;
        }
        // Reject the entire field if it contains anything other than published
        // allergen labels. An ingredient list is not an allergen declaration.
        List<String> labels = new ArrayList<>();
        for (String part : cleaned.split(";")) {
            String name = cleanString(part);
            List<String> canonical = com.simplysip.util.AllergenNames.labels(name);
            if (canonical.isEmpty()) {
                result.known = false;
                return result;
            }
            labels.addAll(canonical);
        }
        if (labels.isEmpty()) return result;
        result.known = true;
        for (String name : labels) {
            Allergen allergen = cache.get(name);
            if (allergen == null) {
                String finalName = name;
                allergen = allergenRepository.findByNameIgnoreCase(finalName).orElseGet(() -> {
                    Allergen created = new Allergen();
                    created.setName(finalName);
                    return allergenRepository.save(created);
                });
                cache.put(name, allergen);
            }
            result.allergens.add(allergen);
        }
        return result;
    }

    static Set<String> parseList(String raw) {
        Set<String> result = new LinkedHashSet<>();
        String cleaned = cleanString(raw);
        if (cleaned == null || "none".equalsIgnoreCase(cleaned)) {
            return result;
        }
        for (String part : cleaned.split(";")) {
            String value = cleanString(part);
            if (value != null) {
                result.add(value);
            }
        }
        return result;
    }

    static String cleanString(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if ("unknown".equalsIgnoreCase(trimmed) || "n/a".equalsIgnoreCase(trimmed) || "na".equalsIgnoreCase(trimmed)) {
            return null;
        }
        return trimmed;
    }

    static Integer parseInteger(String raw) {
        Double number = parseDouble(raw);
        return number == null ? null : (int) Math.round(number);
    }

    static Double parseDouble(String raw) {
        String cleaned = cleanString(raw);
        if (cleaned == null) {
            return null;
        }
        String numeric = cleaned.replaceAll("[^0-9.+-]", "");
        if (numeric.isBlank() || "-".equals(numeric) || ".".equals(numeric) || "+".equals(numeric)) {
            return null;
        }
        try {
            return Double.parseDouble(numeric);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    static BigDecimal parseDecimal(String raw) {
        Double number = parseDouble(raw);
        return number == null ? null : BigDecimal.valueOf(number);
    }

    /**
     * Title-case only when the entire name is lowercase. Leave mixed-case brand/acronym names alone.
     * Preserves symbols such as ® and ™.
     */
    static String titleCaseIfAllLower(String name) {
        if (name == null) {
            return null;
        }
        boolean allLower = name.equals(name.toLowerCase(Locale.ROOT))
                && name.chars().anyMatch(Character::isLetter);
        if (!allLower) {
            return name;
        }
        StringBuilder out = new StringBuilder(name.length());
        boolean capNext = true;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetter(c)) {
                out.append(capNext ? Character.toUpperCase(c) : c);
                capNext = false;
            } else {
                out.append(c);
                capNext = !Character.isDigit(c);
            }
        }
        return out.toString();
    }

    private static Map<String, String> trimHeaderMap(Map<String, Integer> headerMap) {
        Map<String, String> aliases = new HashMap<>();
        if (headerMap == null) {
            return aliases;
        }
        for (String header : headerMap.keySet()) {
            if (header == null) {
                continue;
            }
            aliases.put(header.trim().toLowerCase(Locale.ROOT), header);
        }
        return aliases;
    }

    private static String get(CSVRecord record, Map<String, String> headerAliases, String logicalHeader) {
        String actual = headerAliases.get(logicalHeader.toLowerCase(Locale.ROOT));
        if (actual == null) {
            return null;
        }
        if (!record.isMapped(actual)) {
            return null;
        }
        try {
            String value = record.get(actual);
            return value == null ? null : value.trim();
        } catch (IllegalArgumentException ex) {
            // Short rows (trailing empty columns omitted) — treat as blank.
            return null;
        }
    }

    private static String firstNonBlank(String first, String second) {
        String a = cleanString(first);
        if (a != null) {
            return a;
        }
        return cleanString(second);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static class ImportSummary {
        public int rowsRead;
        public int drinksCreated;
        public int drinksUpdated;
        public int sizesCreated;
        public int sizesUpdated;
        public int locationsCreated;
        public int skipped;
        public int duplicatesSkipped;
        public int imagesSet;
        public int imagesUpdated;
        public int imagesMissing;
        public int invalidUrls;
        public int qualityFlags;
        public final Map<String, Integer> skippedReasons = new LinkedHashMap<>();
        public final List<FileReport> fileReports = new ArrayList<>();
        public final Map<String, CafeReport> cafeReports = new LinkedHashMap<>();
    }

    public static class FileReport {
        public final String filename;
        public String charset = Charset.defaultCharset().name();
        public int rowsRead;
        public int drinksCreated;
        public int drinksUpdated;
        public int sizesCreated;
        public int sizesUpdated;
        public int rowsSkipped;
        public int duplicatesSkipped;
        public int imagesSet;
        public int imagesUpdated;
        public int imagesMissing;
        public int invalidUrls;
        public boolean missingCoordinates;
        public String fileError;
        public final Map<String, Integer> skipReasons = new LinkedHashMap<>();
        public final Set<String> drinksMissingImage = new LinkedHashSet<>();
        public final Set<String> drinksMissingNutrition = new LinkedHashSet<>();
        public final List<String> qualityFlags = new ArrayList<>();

        public FileReport(String filename) {
            this.filename = filename;
        }
    }

    public static class CafeReport {
        public final String cafe;
        public int qualityFlags;
        public int fatExceedsCalories;
        public int missingNutrition;

        public CafeReport(String cafe) {
            this.cafe = cafe;
        }
    }

    private static class AllergenParse {
        boolean known;
        final Set<Allergen> allergens = new HashSet<>();
    }

    public static class LocationSeed {
        public String cafeName;
        public String locationName;
        public String streetAddress;
        public String city;
        public String state;
        public String zip;
        public Double latitude;
        public Double longitude;
        public String imageUrl;
    }

    static final class RawRow {
        final long recordNumber;
        final String cafe;
        final String category;
        final String drink;
        final String size;
        final String ounces;
        final String priceUsd;
        final String calories;
        final String totalFatG;
        final String cholesterolMg;
        final String sodiumMg;
        final String carbsG;
        final String sugarsG;
        final String proteinG;
        final String caffeineMg;
        final String allergens;
        final String description;
        String tags;
        String milkTypes;
        String syrupTypes;
        final String url;
        final String imageUrl;
        final String drinkImageUrl;

        RawRow(
                long recordNumber,
                String cafe,
                String category,
                String drink,
                String size,
                String ounces,
                String priceUsd,
                String calories,
                String totalFatG,
                String cholesterolMg,
                String sodiumMg,
                String carbsG,
                String sugarsG,
                String proteinG,
                String caffeineMg,
                String allergens,
                String description,
                String url,
                String imageUrl,
                String drinkImageUrl) {
            this.recordNumber = recordNumber;
            this.cafe = cafe;
            this.category = category;
            this.drink = drink;
            this.size = size;
            this.ounces = ounces;
            this.priceUsd = priceUsd;
            this.calories = calories;
            this.totalFatG = totalFatG;
            this.cholesterolMg = cholesterolMg;
            this.sodiumMg = sodiumMg;
            this.carbsG = carbsG;
            this.sugarsG = sugarsG;
            this.proteinG = proteinG;
            this.caffeineMg = caffeineMg;
            this.allergens = allergens;
            this.description = description;
            this.url = url;
            this.imageUrl = imageUrl;
            this.drinkImageUrl = drinkImageUrl;
        }

        static RawRow from(CSVRecord record, Map<String, String> headerAliases) {
            RawRow row = new RawRow(
                    record.getRecordNumber(),
                    get(record, headerAliases, "cafe"),
                    get(record, headerAliases, "category"),
                    get(record, headerAliases, "drink"),
                    get(record, headerAliases, "size"),
                    get(record, headerAliases, "ounces"),
                    get(record, headerAliases, "price_usd"),
                    get(record, headerAliases, "calories"),
                    get(record, headerAliases, "total_fat_g"),
                    get(record, headerAliases, "cholesterol_mg"),
                    get(record, headerAliases, "sodium_mg"),
                    get(record, headerAliases, "carbs_g"),
                    get(record, headerAliases, "sugars_g"),
                    get(record, headerAliases, "protein_g"),
                    get(record, headerAliases, "caffeine_mg"),
                    get(record, headerAliases, "allergens"),
                    get(record, headerAliases, "description"),
                    get(record, headerAliases, "url"),
                    get(record, headerAliases, "image_url"),
                    get(record, headerAliases, "drink_image_url"));

            row.tags = get(record, headerAliases, "tags");
            row.milkTypes = get(record, headerAliases, "milk_types");
            row.syrupTypes = get(record, headerAliases, "syrup_types");
            return row;
        }

        String sizeGroupKey() {
            String cafeKey = cafe == null ? "" : cafe.trim().toLowerCase(Locale.ROOT);
            String drinkKey = drink == null ? "" : drink.trim().toLowerCase(Locale.ROOT);
            String sizeKey = cleanString(size) == null ? "standard" : size.trim().toLowerCase(Locale.ROOT);
            return cafeKey + "|" + drinkKey + "|" + sizeKey;
        }

        String fingerprint() {
            return ROW_FIELDS.stream()
                    .map(field -> Objects.toString(fieldValue(field), ""))
                    .collect(Collectors.joining("\u0001"));
        }

        private String fieldValue(String field) {
            return switch (field) {
                case "cafe" -> cafe;
                case "category" -> category;
                case "drink" -> drink;
                case "size" -> size;
                case "ounces" -> ounces;
                case "price_usd" -> priceUsd;
                case "calories" -> calories;
                case "total_fat_g" -> totalFatG;
                case "cholesterol_mg" -> cholesterolMg;
                case "sodium_mg" -> sodiumMg;
                case "carbs_g" -> carbsG;
                case "sugars_g" -> sugarsG;
                case "protein_g" -> proteinG;
                case "caffeine_mg" -> caffeineMg;
                case "allergens" -> allergens;
                case "description" -> description;
                case "url" -> url;
                case "image_url" -> imageUrl;
                case "drink_image_url" -> drinkImageUrl;
                default -> null;
            };
        }
    }

    static final class PreparedRow {
        final RawRow row;
        final String variantLabel;

        PreparedRow(RawRow row, String variantLabel) {
            this.row = row;
            this.variantLabel = variantLabel;
        }
    }
}
