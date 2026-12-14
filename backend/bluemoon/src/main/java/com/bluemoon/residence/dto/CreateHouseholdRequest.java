package com.bluemoon.residence.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code POST /api/households}.
 */
public record CreateHouseholdRequest(
        @NotNull(message = "Không được để trống")
        Long apartmentId,

        @NotNull(message = "Không được để trống")
        @PastOrPresent(message = "Ngày không được ở tương lai")
        LocalDate moveInDate,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String note,

        @NotNull(message = "Không được để trống")
        @Valid
        HeadRequest head
) {

    public CreateHouseholdRequest {
        note = RequestNormalizer.trimToNull(note);
    }
}
