package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.Household;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link Household}. Only the residence module may use it.
 */
public interface HouseholdRepository extends JpaRepository<Household, Long> {

    boolean existsByApartmentId(Long apartmentId);

    boolean existsByApartmentIdAndMoveOutDateIsNull(Long apartmentId);

    @Query("""
            select max(h.moveOutDate) from Household h
            where h.apartment.id = :apartmentId and h.moveOutDate is not null
            """)
    Optional<LocalDate> findLatestMoveOutDateByApartmentId(@Param("apartmentId") Long apartmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> findWithLockById(@Param("id") Long id);

    @Query(
            value = """
                    select h from Household h
                    join fetch h.apartment a
                    left join Resident r
                        on r.household = h
                       and r.relationToHead = com.bluemoon.residence.entity.RelationToHead.HEAD
                       and r.status = com.bluemoon.residence.entity.ResidentStatus.ACTIVE
                    where (:keywordPattern is null
                            or lower(a.code) like lower(:keywordPattern) escape '\\'
                            or lower(r.fullName) like lower(:keywordPattern) escape '\\')
                      and (:apartmentId is null or a.id = :apartmentId)
                      and (:active is null
                            or (:active = true and h.moveOutDate is null)
                            or (:active = false and h.moveOutDate is not null))
                    """,
            countQuery = """
                    select count(h) from Household h
                    join h.apartment a
                    left join Resident r
                        on r.household = h
                       and r.relationToHead = com.bluemoon.residence.entity.RelationToHead.HEAD
                       and r.status = com.bluemoon.residence.entity.ResidentStatus.ACTIVE
                    where (:keywordPattern is null
                            or lower(a.code) like lower(:keywordPattern) escape '\\'
                            or lower(r.fullName) like lower(:keywordPattern) escape '\\')
                      and (:apartmentId is null or a.id = :apartmentId)
                      and (:active is null
                            or (:active = true and h.moveOutDate is null)
                            or (:active = false and h.moveOutDate is not null))
                    """
    )
    Page<Household> search(
            @Param("keywordPattern") String keywordPattern,
            @Param("apartmentId") Long apartmentId,
            @Param("active") Boolean active,
            Pageable pageable
    );

    @Query("select h.id from Household h where h.apartment.id = :apartmentId and h.moveOutDate is null")
    Optional<Long> findActiveIdByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("select h.apartment.id from Household h where h.id = :householdId")
    Optional<Long> findApartmentIdById(@Param("householdId") Long householdId);

    @Query("""
            select new com.bluemoon.residence.repository.ActiveHouseholdHeadProjection(
                h.apartment.id, h.id, r.id, r.fullName
            )
            from Household h
            left join Resident r
                on r.household = h
               and r.relationToHead = com.bluemoon.residence.entity.RelationToHead.HEAD
               and r.status = com.bluemoon.residence.entity.ResidentStatus.ACTIVE
            where h.apartment.id in :apartmentIds
              and h.moveOutDate is null
            """)
    List<ActiveHouseholdHeadProjection> findActiveHouseholdHeadsByApartmentIds(
            @Param("apartmentIds") Collection<Long> apartmentIds
    );

    List<Household> findByApartmentIdInAndMoveOutDateIsNull(Collection<Long> apartmentIds);
}
