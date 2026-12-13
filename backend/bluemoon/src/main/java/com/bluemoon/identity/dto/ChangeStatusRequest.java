package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.AccountStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for {@code PUT /api/admin/users/{id}/status}.
 */
public record ChangeStatusRequest(
        @NotNull(message = "Vui lòng chọn trạng thái")
        AccountStatus status
) {
}
