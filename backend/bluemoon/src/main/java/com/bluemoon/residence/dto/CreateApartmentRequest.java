package com.bluemoon.residence.dto;

import com.bluemoon.residence.entity.ApartmentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Request body for {@code POST /api/apartments}. An apartment always starts with at least one owner,
 * with exactly one primary owner (ADR 0008).
 */
public record CreateApartmentRequest(
        @NotBlank(message = "Không được để trống")
        @Pattern(
                regexp = "^[A-Z0-9-]{1,10}$",
                message = "Mã căn hộ tối đa 10 ký tự, chỉ gồm chữ không dấu, số và dấu gạch ngang"
        )
        String code,

        @NotNull(message = "Không được để trống")
        @Min(value = 1, message = "Tầng phải lớn hơn hoặc bằng 1")
        Integer floor,

        @NotNull(message = "Không được để trống")
        @DecimalMin(value = "0", inclusive = false, message = "Diện tích phải lớn hơn 0")
        @Digits(
                integer = 6,
                fraction = 2,
                message = "Diện tích tối đa 6 chữ số phần nguyên và 2 chữ số thập phân"
        )
        BigDecimal areaM2,

        @NotNull(message = "Vui lòng chọn loại căn hộ")
        ApartmentType type,

        @NotEmpty(message = "Căn hộ phải có ít nhất một chủ sở hữu")
        List<@NotNull(message = "Không được để trống") @Valid OwnerRequest> owners
) {

    public CreateApartmentRequest {
        code = normalizeCode(code);
    }

    private static String normalizeCode(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(Locale.ROOT);
    }
}
