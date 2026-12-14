package com.bluemoon.residence.api;

/**
 * Minimal apartment view exposed to other modules (e.g. {@code billing}) when enriching obligations,
 * payments, and notices with apartment codes without loading the full apartment catalog.
 */
public record ApartmentSummaryDTO(
        Long id,
        String code
) {
}
