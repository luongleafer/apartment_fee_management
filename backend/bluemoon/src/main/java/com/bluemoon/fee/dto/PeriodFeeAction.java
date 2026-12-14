package com.bluemoon.fee.dto;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Locale;

/**
 * Per-item action in {@code PATCH /api/periods/{id}/fees}.
 * Accepts case-insensitive {@code update} or {@code delete}.
 */
public enum PeriodFeeAction {
    UPDATE,
    DELETE;

    @JsonCreator
    public static PeriodFeeAction fromValue(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.toUpperCase(Locale.ROOT)) {
            case "UPDATE" -> UPDATE;
            case "DELETE" -> DELETE;
            default -> throw new IllegalArgumentException("Invalid period fee action: " + raw);
        };
    }
}
