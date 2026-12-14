package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.Household;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Spring Data repository for {@link Household}. Only the residence module may use it.
 */
public interface HouseholdRepository extends JpaRepository<Household, Long> {

    boolean existsByApartmentId(Long apartmentId);

    @Query("select h.id from Household h where h.apartment.id = :apartmentId and h.moveOutDate is null")
    Optional<Long> findActiveIdByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("select h.apartment.id from Household h where h.id = :householdId")
    Optional<Long> findApartmentIdById(@Param("householdId") Long householdId);
}
