package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.TempResidence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Spring Data repository for {@link TempResidence}. Only the residence module may use it.
 */
public interface TempResidenceRepository extends JpaRepository<TempResidence, Long> {

    List<TempResidence> findByResidentIdAndFromDateGreaterThanEqual(Long residentId, LocalDate fromDate);

    @Query("""
            select count(t) > 0 from TempResidence t
            where t.resident.id = :residentId
              and t.fromDate <= :toDate
              and t.toDate >= :fromDate
            """)
    boolean existsOverlapping(
            @Param("residentId") Long residentId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query(
            value = """
                    select t from TempResidence t
                    join fetch t.resident r
                    join fetch r.household h
                    join fetch h.apartment a
                    where (:residentId is null or r.id = :residentId)
                      and (:householdId is null or h.id = :householdId)
                      and (:activeOn is null
                            or (t.fromDate <= :activeOn
                                and t.toDate >= :activeOn
                                and r.status = com.bluemoon.residence.entity.ResidentStatus.ACTIVE))
                    """,
            countQuery = """
                    select count(t) from TempResidence t
                    join t.resident r
                    join r.household h
                    join h.apartment a
                    where (:residentId is null or r.id = :residentId)
                      and (:householdId is null or h.id = :householdId)
                      and (:activeOn is null
                            or (t.fromDate <= :activeOn
                                and t.toDate >= :activeOn
                                and r.status = com.bluemoon.residence.entity.ResidentStatus.ACTIVE))
                    """
    )
    Page<TempResidence> search(
            @Param("residentId") Long residentId,
            @Param("householdId") Long householdId,
            @Param("activeOn") LocalDate activeOn,
            Pageable pageable
    );

    @Query("""
            select t from TempResidence t
            where t.resident.id in :residentIds
              and t.fromDate <= :date
              and t.toDate >= :date
            """)
    List<TempResidence> findCoveringForResidents(
            @Param("residentIds") Collection<Long> residentIds,
            @Param("date") LocalDate date
    );
}
