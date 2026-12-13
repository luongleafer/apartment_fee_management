package com.bluemoon.identity.dto;

import com.bluemoon.common.validation.ValidPassword;
import com.bluemoon.identity.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Body of {@code POST /api/admin/users}. Inputs are normalized in the compact constructor before
 * Bean Validation runs; {@code temporaryPassword} is never trimmed (only all-whitespace becomes {@code null})
 * and is redacted in {@link #toString()}.
 */
public record CreateUserRequest(
        @NotBlank(message = "Không được để trống")
        @Pattern(
                regexp = "^[A-Za-z0-9][A-Za-z0-9._-]{1,48}[A-Za-z0-9]$",
                message = "Tên đăng nhập 3–50 ký tự, chỉ gồm chữ không dấu, số, dấu chấm, gạch dưới, gạch ngang; bắt đầu và kết thúc bằng chữ hoặc số"
        )
        String username,

        @NotBlank(message = "Không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự")
        String fullName,

        @Email(message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email tối đa 100 ký tự")
        String email,

        @Pattern(regexp = "^0\\d{9}$", message = "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng số 0")
        String phone,

        @NotNull(message = "Vui lòng chọn vai trò")
        Role role,

        @ValidPassword(optional = true)
        String temporaryPassword
) {

    public CreateUserRequest {
        username = (username == null || username.isBlank()) ? null : username.trim().toLowerCase(Locale.ROOT);
        fullName = (fullName == null || fullName.isBlank()) ? null : fullName.trim();
        email = (email == null || email.isBlank()) ? null : email.trim().toLowerCase(Locale.ROOT);
        phone = (phone == null || phone.isBlank()) ? null : phone.trim();
        temporaryPassword = (temporaryPassword == null || temporaryPassword.isBlank()) ? null : temporaryPassword;
    }

    @Override
    public String toString() {
        return "CreateUserRequest[username=" + username
                + ", fullName=" + fullName
                + ", email=" + email
                + ", phone=" + phone
                + ", role=" + role
                + ", temporaryPassword=[REDACTED]]";
    }
}
