package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Request body for {@code POST /api/residents/{id}/changes}.
 */
public record ResidenceChangeRequest(
        @NotNull(message = "Vui lòng chọn loại biến đổi")
        ResidenceChangeType type,

        @NotNull(message = "Không được để trống")
        @PastOrPresent(message = "Ngày không được ở tương lai")
        LocalDate changeDate,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String note,

        Long toHouseholdId,

        RelationToHead relationToHead,

        @Valid
        NewHeadRequest newHead,

        List<@NotNull(message = "Không được để trống") @Valid RelationItem> relations
) {

    public ResidenceChangeRequest {
        note = RequestNormalizer.trimToNull(note);
    }
}
