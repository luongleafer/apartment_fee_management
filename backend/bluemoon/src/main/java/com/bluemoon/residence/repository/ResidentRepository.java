package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link Resident}. Only the residence module may use it.
 */
public interface ResidentRepository extends JpaRepository<Resident, Long> {

    @Query("select r.household.id from Resident r where r.id = :id")
    Optional<Long> findHouseholdIdById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Resident r where r.id = :id")
    Optional<Resident> findWithLockById(@Param("id") Long id);

    boolean existsByIdNumber(String idNumber);

    boolean existsByIdNumberAndIdNot(String idNumber, Long id);

    List<Resident> findByHouseholdIdAndStatus(Long householdId, ResidentStatus status);

    Optional<Resident> findByHouseholdIdAndRelationToHeadAndStatus(
            Long householdId,
            RelationToHead relationToHead,
            ResidentStatus status
    );

    long countByHouseholdIdAndStatus(Long householdId, ResidentStatus status);

    List<Resident> findByHouseholdIdInAndRelationToHeadAndStatus(
            Collection<Long> householdIds,
            RelationToHead relationToHead,
            ResidentStatus status
    );

    @Query("""
            select new com.bluemoon.residence.repository.HouseholdMemberCount(r.household.id, count(r))
            from Resident r
            where r.household.id in :householdIds
              and r.status = :status
            group by r.household.id
            """)
    List<HouseholdMemberCount> countByHouseholdIds(
            @Param("householdIds") Collection<Long> householdIds,
            @Param("status") ResidentStatus status
    );

    @Query(
            value = """
                    select r from Resident r
                    join fetch r.household h
                    join fetch h.apartment a
                    where (:keywordPattern is null
                            or lower(r.fullName) like lower(:keywordPattern) escape '\\'
                            or r.idNumber like :keywordPattern escape '\\')
                      and (:householdId is null or h.id = :householdId)
                      and (:apartmentId is null or a.id = :apartmentId)
                      and (:status is null or r.status = :status)
                      and (:residenceType is null or r.residenceType = :residenceType)
                    """,
            countQuery = """
                    select count(r) from Resident r
                    join r.household h
                    join h.apartment a
                    where (:keywordPattern is null
                            or lower(r.fullName) like lower(:keywordPattern) escape '\\'
                            or r.idNumber like :keywordPattern escape '\\')
                      and (:householdId is null or h.id = :householdId)
                      and (:apartmentId is null or a.id = :apartmentId)
                      and (:status is null or r.status = :status)
                      and (:residenceType is null or r.residenceType = :residenceType)
                    """
    )
    Page<Resident> search(
            @Param("keywordPattern") String keywordPattern,
            @Param("householdId") Long householdId,
            @Param("apartmentId") Long apartmentId,
            @Param("status") ResidentStatus status,
            @Param("residenceType") ResidenceType residenceType,
            Pageable pageable
    );
}
