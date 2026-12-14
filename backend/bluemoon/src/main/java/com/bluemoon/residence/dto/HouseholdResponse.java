package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.Resident;

import java.time.LocalDate;

/**
 * Household summary item returned by {@code GET /api/households}.
 */
public record HouseholdResponse(
        Long id,
        Long apartmentId,
        String apartmentCode,
        LocalDate moveInDate,
        LocalDate moveOutDate,
        HeadSummary head,
        long activeMemberCount
) {

    public static HouseholdResponse of(Household household, Resident headOrNull, long activeMemberCount) {
        return new HouseholdResponse(
                household.getId(),
                household.getApartment().getId(),
                household.getApartment().getCode(),
                household.getMoveInDate(),
                household.getMoveOutDate(),
                headOrNull != null ? HeadSummary.from(headOrNull) : null,
                activeMemberCount
        );
    }
}
