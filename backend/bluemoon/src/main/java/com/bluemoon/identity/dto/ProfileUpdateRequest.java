package com.bluemoon.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Body of {@code PUT /api/me} and {@code PUT /api/admin/users/{id}}. Inputs are normalized in the compact
 * constructor before Bean Validation runs so surrounding spaces and blank optional values are handled cleanly.
 */
public record ProfileUpdateRequest(
        @NotBlank(message = "Không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @Email(message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email tối đa 100 ký tự")
        String email,

        @Pattern(regexp = "^0\\d{9}$", message = "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
        String phone
) {

    public ProfileUpdateRequest {
        fullName = (fullName == null || fullName.isBlank()) ? null : fullName.trim();
        email = (email == null || email.isBlank()) ? null : email.trim().toLowerCase(Locale.ROOT);
        phone = (phone == null || phone.isBlank()) ? null : phone.trim();
    }
}
