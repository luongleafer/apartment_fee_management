package com.bluemoon.identity.dto;

import com.bluemoon.identity.entity.Role;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for {@code PUT /api/admin/users/{id}/role}.
 */
public record ChangeRoleRequest(
        @NotNull(message = "Vui lòng chọn vai trò")
        Role role
) {
}
