package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;

import java.time.LocalDate;

/**
 * Resident view returned by {@code GET /api/residents}, {@code GET /api/residents/{id}}, and household detail responses.
 */
public record ResidentResponse(
        Long id,
        Long householdId,
        String apartmentCode,
        String fullName,
        LocalDate dateOfBirth,
        Gender gender,
        String idNumber,
        RelationToHead relationToHead,
        ResidenceType residenceType,
        ResidentStatus status
) {

    public static ResidentResponse of(Resident resident) {
        Household household = resident.getHousehold();
        return new ResidentResponse(
                resident.getId(),
                household.getId(),
                household.getApartment().getCode(),
                resident.getFullName(),
                resident.getDateOfBirth(),
                resident.getGender(),
                resident.getIdNumber(),
                resident.getRelationToHead(),
                resident.getResidenceType(),
                resident.getStatus()
        );
    }
}
