package com.bluemoon.residence.repository;

import com.bluemoon.residence.entity.ApartmentOwner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository for {@link ApartmentOwner}. Only the residence module may use it.
 */
public interface ApartmentOwnerRepository extends JpaRepository<ApartmentOwner, Long> {

    @Query("""
            select o from ApartmentOwner o
            where o.apartment.id in :apartmentIds
              and o.primary = true
              and o.toDate is null
            """)
    List<ApartmentOwner> findCurrentPrimaryOwnersByApartmentIds(@Param("apartmentIds") Collection<Long> apartmentIds);

    @Query("""
            select new com.bluemoon.residence.repository.CurrentOwnerContactProjection(
                o.apartment.id, o.fullName, o.phone, o.residentId, o.primary
            )
            from ApartmentOwner o
            where o.apartment.id in :apartmentIds
              and o.toDate is null
            """)
    List<CurrentOwnerContactProjection> findCurrentOwnerContactsByApartmentIds(
            @Param("apartmentIds") Collection<Long> apartmentIds
    );

    @Query("""
            select o from ApartmentOwner o
            where o.apartment.id = :apartmentId
              and o.primary = true
              and o.toDate is null
            """)
    Optional<ApartmentOwner> findCurrentPrimaryOwnerByApartmentId(@Param("apartmentId") Long apartmentId);

    List<ApartmentOwner> findByApartmentIdAndToDateIsNull(Long apartmentId);

    List<ApartmentOwner> findByApartmentIdOrderByFromDateDescIdDesc(Long apartmentId);

    List<ApartmentOwner> findByApartmentIdAndToDateIsNullOrderByFromDateDescIdDesc(Long apartmentId);

    boolean existsByApartmentIdAndToDateIsNotNull(Long apartmentId);

    void deleteByApartmentId(Long apartmentId);
}
