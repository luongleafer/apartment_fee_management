package com.bluemoon.residence.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Successor head selection and updated relations for remaining members when the current head leaves a household.
 */
public record NewHeadRequest(
        @NotNull(message = "Không được để trống")
        Long residentId,

        @NotNull(message = "Không được để trống")
        List<@NotNull(message = "Không được để trống") @Valid RelationItem> relations
) {
}
