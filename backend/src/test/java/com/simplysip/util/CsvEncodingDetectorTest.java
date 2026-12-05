package com.simplysip.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvEncodingDetectorTest {

    @Test
    @DisplayName("Valid UTF-8 is kept without fallback")
    void validUtf8() {
        byte[] bytes = "café®™".getBytes(StandardCharsets.UTF_8);
        CsvEncodingDetector.DecodeResult result = CsvEncodingDetector.decode(bytes);
        assertFalse(result.usedFallback());
        assertEquals(StandardCharsets.UTF_8, result.charset());
        assertEquals("café®™", result.text());
    }

    @Test
    @DisplayName("Windows-1252 bytes with ñ and é fall back and preserve characters")
    void windows1252FallbackPreservesSpecialChars() {
        // "señor café" encoded as Windows-1252 is not valid UTF-8
        byte[] bytes = "señor café".getBytes(CsvEncodingDetector.WINDOWS_1252);
        assertFalse(CsvEncodingDetector.isValidUtf8(bytes));

        CsvEncodingDetector.DecodeResult result = CsvEncodingDetector.decode(bytes);
        assertTrue(result.usedFallback());
        assertEquals(CsvEncodingDetector.WINDOWS_1252, result.charset());
        assertEquals("señor café", result.text());
    }
}
