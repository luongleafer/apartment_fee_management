package com.bluemoon.residence.dto;

import com.bluemoon.identity.api.AccountSummaryDTO;

import java.util.Map;

/**
 * Reference to a board member account ({@code id} and display {@code fullName}) embedded in change history responses.
 */
public record AccountRef(
        Long id,
        String fullName
) {

    public static AccountRef from(Long id, Map<Long, AccountSummaryDTO> accounts) {
        if (id == null) {
            return null;
        }
        AccountSummaryDTO summary = accounts != null ? accounts.get(id) : null;
        return new AccountRef(id, summary != null ? summary.fullName() : null);
    }
}
