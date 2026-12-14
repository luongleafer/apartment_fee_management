package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code POST /api/households/{id}/residents}.
 */
public record AddResidentRequest(
        Long residentId,

        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @PastOrPresent(message = "Ngày sinh không được ở tương lai")
        LocalDate dateOfBirth,

        Gender gender,

        @Pattern(regexp = "^\\d{12}$", message = "CCCD phải gồm đúng 12 chữ số")
        String idNumber,

        @NotNull(message = "Vui lòng chọn quan hệ với chủ hộ")
        RelationToHead relationToHead,

        @NotNull(message = "Vui lòng chọn loại cư trú")
        ResidenceType residenceType,

        @NotNull(message = "Vui lòng chọn loại biến đổi")
        ResidenceChangeType changeType,

        @PastOrPresent(message = "Ngày không được ở tương lai")
        LocalDate changeDate,

        @Size(max = 255, message = "Tối đa 255 ký tự")
        String note,

        @Valid
        TemporaryResidenceInput temporaryResidence
) {

    public AddResidentRequest {
        fullName = RequestNormalizer.trimToNull(fullName);
        idNumber = RequestNormalizer.trimToNull(idNumber);
        note = RequestNormalizer.trimToNull(note);
    }
}
