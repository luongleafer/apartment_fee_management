package com.bluemoon.residence.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code POST /api/temp-residences}.
 */
public record CreateTempResidenceRequest(
        @NotNull(message = "Không được để trống")
        Long residentId,

        @NotNull(message = "Không được để trống")
        LocalDate fromDate,

        @NotNull(message = "Không được để trống")
        LocalDate toDate,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String reason
) {

    public CreateTempResidenceRequest {
        reason = RequestNormalizer.trimToNull(reason);
    }
}
