package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.Household;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data repository for {@link Household}. Only the residence module may use it.
 */
public interface HouseholdRepository extends JpaRepository<Household, Long> {

    boolean existsByApartmentId(Long apartmentId);
}
