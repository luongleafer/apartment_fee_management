package com.bluemoon.residence.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code POST /api/households/{id}/move-out}.
 */
public record MoveOutRequest(
        @NotNull(message = "Không được để trống")
        @PastOrPresent(message = "Ngày không được ở tương lai")
        LocalDate moveOutDate,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String note
) {

    public MoveOutRequest {
        note = RequestNormalizer.trimToNull(note);
    }
}
