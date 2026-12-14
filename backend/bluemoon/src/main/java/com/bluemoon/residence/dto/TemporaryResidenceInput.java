package com.bluemoon.residence.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Temporary residence registration input accompanying resident creation when {@code residenceType} is {@code TEMPORARY}.
 */
public record TemporaryResidenceInput(
        LocalDate fromDate,

        @NotNull(message = "Không được để trống")
        LocalDate toDate,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String reason
) {

    public TemporaryResidenceInput {
        reason = RequestNormalizer.trimToNull(reason);
    }
}
