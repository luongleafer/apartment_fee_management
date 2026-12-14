package com.bluemoon.residence.repository;

/**
 * Projection holding the number of matching residents for a household.
 */
public record HouseholdMemberCount(Long householdId, long count) {
}
