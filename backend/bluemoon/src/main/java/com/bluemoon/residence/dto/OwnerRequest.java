package com.bluemoon.residence.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Owner input used when creating an apartment (initial owners) and when adding an owner to an existing apartment.
 */
public record OwnerRequest(
        @NotBlank(message = "Không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @Pattern(regexp = "^\\d{12}$", message = "CCCD phải gồm đúng 12 chữ số")
        String idNumber,

        @Pattern(regexp = "^0\\d{9}$", message = "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
        String phone,

        @NotNull(message = "Không được để trống")
        Boolean isPrimary,

        @NotNull(message = "Không được để trống")
        LocalDate fromDate
) {

    public OwnerRequest {
        fullName = trimToNull(fullName);
        idNumber = trimToNull(idNumber);
        phone = trimToNull(phone);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
