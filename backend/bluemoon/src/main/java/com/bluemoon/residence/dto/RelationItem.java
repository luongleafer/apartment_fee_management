package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.RelationToHead;
import jakarta.validation.constraints.NotNull;

/**
 * Updated relation of a remaining active member to the new head of household.
 */
public record RelationItem(
        @NotNull(message = "Không được để trống")
        Long residentId,

        @NotNull(message = "Vui lòng chọn quan hệ với chủ hộ")
        RelationToHead relationToHead
) {
}
