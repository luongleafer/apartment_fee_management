package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.Gender;
import com.bluemoon.residence.entity.RelationToHead;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request body for {@code PUT /api/residents/{id}} to edit an active resident's profile and relation.
 */
public record UpdateResidentRequest(
        @NotBlank(message = "Không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @NotNull(message = "Không được để trống")
        @PastOrPresent(message = "Ngày sinh không được ở tương lai")
        LocalDate dateOfBirth,

        @NotNull(message = "Vui lòng chọn giới tính")
        Gender gender,

        @Pattern(regexp = "^\\d{12}$", message = "CCCD phải gồm đúng 12 chữ số")
        String idNumber,

        @NotNull(message = "Vui lòng chọn quan hệ với chủ hộ")
        RelationToHead relationToHead
) {

    public UpdateResidentRequest {
        fullName = RequestNormalizer.trimToNull(fullName);
        idNumber = RequestNormalizer.trimToNull(idNumber);
    }
}
