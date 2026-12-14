package com.bluemoon.identity.api;

/**
 * What another module may know about one account: its id and display name. Contact details (email, phone),
 * username, role and status stay inside identity.
 */
public record AccountSummaryDTO(
        Long id,
        String fullName
) {
}
