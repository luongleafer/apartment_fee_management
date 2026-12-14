package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.ResidenceType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Head-of-household payload inside {@link CreateHouseholdRequest}. Conditionally required fields
 * ({@code fullName}, {@code dateOfBirth}, {@code gender}, {@code residenceType}, {@code temporaryResidence},
 * {@code newHead}) are validated by the service depending on whether {@code residentId} is supplied.
 */
public record HeadRequest(
        Long residentId,

        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @PastOrPresent(message = "Ngày sinh không được ở tương lai")
        LocalDate dateOfBirth,

        Gender gender,

        @Pattern(regexp = "^\\d{12}$", message = "CCCD phải gồm đúng 12 chữ số")
        String idNumber,

        ResidenceType residenceType,

        @Valid
        TemporaryResidenceInput temporaryResidence,

        @Valid
        NewHeadRequest newHead
) {

    public HeadRequest {
        fullName = RequestNormalizer.trimToNull(fullName);
        idNumber = RequestNormalizer.trimToNull(idNumber);
    }
}
