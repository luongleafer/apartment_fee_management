package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.TempAbsence;

import java.time.LocalDate;

/**
 * Temporary absence registration view returned by {@code GET/POST /api/temp-absences}.
 */
public record TempAbsenceResponse(
        Long id,
        Long residentId,
        String residentFullName,
        Long householdId,
        String apartmentCode,
        LocalDate fromDate,
        LocalDate toDate,
        String destination,
        String reason
) {

    public static TempAbsenceResponse from(TempAbsence tempAbsence) {
        Resident resident = tempAbsence.getResident();
        Household household = resident.getHousehold();
        return new TempAbsenceResponse(
                tempAbsence.getId(),
                resident.getId(),
                resident.getFullName(),
                household.getId(),
                household.getApartment().getCode(),
                tempAbsence.getFromDate(),
                tempAbsence.getToDate(),
                tempAbsence.getDestination(),
                tempAbsence.getReason()
        );
    }
}
