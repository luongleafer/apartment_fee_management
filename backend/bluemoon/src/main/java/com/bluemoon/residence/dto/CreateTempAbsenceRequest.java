package com.bluemoon.residence.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code POST /api/temp-absences}.
 */
public record CreateTempAbsenceRequest(
        @NotNull(message = "Không được để trống")
        Long residentId,

        @NotNull(message = "Không được để trống")
        LocalDate fromDate,

        @NotNull(message = "Không được để trống")
        LocalDate toDate,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String destination,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String reason
) {

    public CreateTempAbsenceRequest {
        destination = RequestNormalizer.trimToNull(destination);
        reason = RequestNormalizer.trimToNull(reason);
    }
}
