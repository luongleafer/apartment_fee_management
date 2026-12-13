package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.ApartmentOwner;

import java.time.LocalDate;

/**
 * Full ownership record returned in apartment details and owner endpoints (ADR 0008).
 */
public record OwnerResponse(
        Long id,
        Long apartmentId,
        String fullName,
        String idNumber,
        String phone,
        Long residentId,
        boolean isPrimary,
        LocalDate fromDate,
        LocalDate toDate
) {

    public static OwnerResponse from(ApartmentOwner owner) {
        return new OwnerResponse(
                owner.getId(),
                owner.getApartment().getId(),
                owner.getFullName(),
                owner.getIdNumber(),
                owner.getPhone(),
                owner.getResidentId(),
                owner.isPrimary(),
                owner.getFromDate(),
                owner.getToDate()
        );
    }
}
