package com.simplysip.util;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Decodes CSV bytes as UTF-8 when valid; otherwise falls back to Windows-1252
 * so characters like ñ, é, ®, and ™ are preserved.
 */
public final class CsvEncodingDetector {

    public static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private CsvEncodingDetector() {
    }

    public static DecodeResult decode(byte[] bytes) {
        if (bytes == null) {
            return new DecodeResult("", StandardCharsets.UTF_8, false);
        }
        if (isValidUtf8(bytes)) {
            return new DecodeResult(new String(bytes, StandardCharsets.UTF_8), StandardCharsets.UTF_8, false);
        }
        return new DecodeResult(new String(bytes, WINDOWS_1252), WINDOWS_1252, true);
    }

    static boolean isValidUtf8(byte[] bytes) {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            decoder.decode(ByteBuffer.wrap(bytes));
            return true;
        } catch (CharacterCodingException ex) {
            return false;
        }
    }

    public record DecodeResult(String text, Charset charset, boolean usedFallback) {
    }
}
