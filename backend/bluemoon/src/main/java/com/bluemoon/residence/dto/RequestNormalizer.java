package com.bluemoon.residence.dto;

import java.util.Locale;

/**
 * Package-private string normalization helpers shared by residence request DTOs.
 */
final class RequestNormalizer {

    private RequestNormalizer() {
    }

    static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String normalizeCode(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        return isAscii(trimmed) ? trimmed.toUpperCase(Locale.ROOT) : trimmed;
    }

    private static boolean isAscii(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) > 0x7F) {
                return false;
            }
        }
        return true;
    }
}
