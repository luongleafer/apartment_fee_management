package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceChangeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link ResidenceChange}. Only the residence module may use it.
 */
public interface ResidenceChangeRepository extends JpaRepository<ResidenceChange, Long> {

    List<ResidenceChange> findByResidentIdOrderByChangeDateDescIdDesc(Long residentId);

    @Query("select max(c.changeDate) from ResidenceChange c where c.resident.id = :residentId")
    Optional<LocalDate> findLatestChangeDateOfResident(@Param("residentId") Long residentId);

    @Query("""
            select max(c.changeDate) from ResidenceChange c
            left join c.fromHousehold fh
            where c.household.id = :householdId
               or fh.id = :householdId
            """)
    Optional<LocalDate> findLatestChangeDateTouchingHousehold(@Param("householdId") Long householdId);

    @Query("""
            select min(c.changeDate) from ResidenceChange c
            where c.household.id = :householdId
              and c.id <> :excludedChangeId
            """)
    Optional<LocalDate> findEarliestChangeDateInHouseholdExcluding(
            @Param("householdId") Long householdId,
            @Param("excludedChangeId") Long excludedChangeId
    );

    @Query("""
            select min(c.changeDate) from ResidenceChange c
            where c.resident.id = :residentId
              and c.type <> :excluded
            """)
    Optional<LocalDate> findEarliestChangeDateOfResidentExcludingType(
            @Param("residentId") Long residentId,
            @Param("excluded") ResidenceChangeType excluded
    );

    Optional<ResidenceChange> findFirstByHouseholdIdOrderByIdAsc(Long householdId);

    Optional<ResidenceChange> findFirstByResidentIdAndType(Long residentId, ResidenceChangeType type);

    @Query("""
            select max(c.changeDate) from ResidenceChange c
            where c.resident.id = :residentId
              and c.id < :beforeChangeId
            """)
    Optional<LocalDate> findLatestChangeDateOfResidentBefore(
            @Param("residentId") Long residentId,
            @Param("beforeChangeId") Long beforeChangeId
    );

    @Query("""
            select max(c.changeDate) from ResidenceChange c
            where c.resident.id = :residentId
              and c.type in (
                  com.bluemoon.residence.entity.ResidenceChangeType.BIRTH,
                  com.bluemoon.residence.entity.ResidenceChangeType.MOVE_IN
              )
            """)
    Optional<LocalDate> findLatestEntryDateOfResident(@Param("residentId") Long residentId);
}
