package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Resident;

/**
 * Compact summary of a household's active head embedded in household responses.
 */
public record HeadSummary(
        Long id,
        String fullName
) {

    public static HeadSummary from(Resident resident) {
        return new HeadSummary(resident.getId(), resident.getFullName());
    }
}
