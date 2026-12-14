package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.TempResidence;

import java.time.LocalDate;

/**
 * Temporary residence registration view returned by {@code GET/POST /api/temp-residences}.
 */
public record TempResidenceResponse(
        Long id,
        Long residentId,
        String residentFullName,
        Long householdId,
        String apartmentCode,
        LocalDate fromDate,
        LocalDate toDate,
        String reason
) {

    public static TempResidenceResponse from(TempResidence tempResidence) {
        Resident resident = tempResidence.getResident();
        Household household = resident.getHousehold();
        return new TempResidenceResponse(
                tempResidence.getId(),
                resident.getId(),
                resident.getFullName(),
                household.getId(),
                household.getApartment().getCode(),
                tempResidence.getFromDate(),
                tempResidence.getToDate(),
                tempResidence.getReason()
        );
    }
}
