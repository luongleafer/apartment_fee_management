package com.bluemoon.residence.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

/**
 * Request body for {@code PUT /api/households/{id}} to correct a household's move-in date.
 */
public record UpdateHouseholdRequest(
        @NotNull(message = "Không được để trống")
        @PastOrPresent(message = "Ngày không được ở tương lai")
        LocalDate moveInDate
) {
}
