package com.bluemoon.residence.service;

import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.residence.api.ApartmentQueryService;
import com.bluemoon.residence.api.ApartmentSummaryDTO;
import com.bluemoon.residence.api.BillingApartmentDTO;
import com.bluemoon.residence.api.NoticeRecipientDTO;
import com.bluemoon.residence.api.NoticeRecipientType;
import com.bluemoon.residence.repository.ActiveHouseholdHeadProjection;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.CurrentOwnerContactProjection;
import com.bluemoon.residence.repository.HouseholdRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implementation of the residence module's cross-module query contract ({@link ApartmentQueryService}, ADR 0009).
 */
@Service
public class ApartmentQueryServiceImpl implements ApartmentQueryService {

    private final ApartmentRepository apartmentRepository;
    private final HouseholdRepository householdRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;

    public ApartmentQueryServiceImpl(
            ApartmentRepository apartmentRepository,
            HouseholdRepository householdRepository,
            ApartmentOwnerRepository apartmentOwnerRepository
    ) {
        this.apartmentRepository = apartmentRepository;
        this.householdRepository = householdRepository;
        this.apartmentOwnerRepository = apartmentOwnerRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingApartmentDTO> getApartmentsForBilling() {
        return apartmentRepository.findAllForBilling();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ApartmentSummaryDTO> getApartmentSummaries(Collection<Long> apartmentIds) {
        Set<Long> uniqueIds = filterNonNullIds(apartmentIds);
        if (uniqueIds.isEmpty()) {
            return Map.of();
        }
        return apartmentRepository.findSummariesByIds(uniqueIds).stream()
                .collect(Collectors.toMap(ApartmentSummaryDTO::id, Function.identity()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, NoticeRecipientDTO> getNoticeRecipients(Collection<Long> apartmentIds) {
        Set<Long> uniqueIds = filterNonNullIds(apartmentIds);
        if (uniqueIds.isEmpty()) {
            return Map.of();
        }

        List<ApartmentSummaryDTO> apartments = apartmentRepository.findSummariesByIds(uniqueIds);
        if (apartments.isEmpty()) {
            return Map.of();
        }

        Set<Long> existingIds = apartments.stream()
                .map(ApartmentSummaryDTO::id)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Map<Long, ActiveHouseholdHeadProjection> activeHeadsByAptId =
                householdRepository.findActiveHouseholdHeadsByApartmentIds(existingIds).stream()
                        .collect(Collectors.toMap(
                                ActiveHouseholdHeadProjection::apartmentId,
                                Function.identity()
                        ));

        Map<Long, List<CurrentOwnerContactProjection>> currentOwnersByAptId = new LinkedHashMap<>();
        for (CurrentOwnerContactProjection owner :
                apartmentOwnerRepository.findCurrentOwnerContactsByApartmentIds(existingIds)) {
            currentOwnersByAptId.computeIfAbsent(owner.apartmentId(), k -> new ArrayList<>()).add(owner);
        }

        Map<Long, NoticeRecipientDTO> result = new LinkedHashMap<>();
        for (ApartmentSummaryDTO apartment : apartments) {
            Long aptId = apartment.id();
            ActiveHouseholdHeadProjection activeHead = activeHeadsByAptId.get(aptId);
            List<CurrentOwnerContactProjection> owners = currentOwnersByAptId.getOrDefault(aptId, List.of());
            Long activeHouseholdId = activeHead != null ? activeHead.householdId() : null;

            if (activeHead != null && activeHead.headResidentId() != null) {
                String phone = resolveOwnerPhoneForResident(owners, activeHead.headResidentId());
                result.put(aptId, new NoticeRecipientDTO(
                        aptId,
                        apartment.code(),
                        activeHouseholdId,
                        activeHead.headFullName(),
                        phone,
                        NoticeRecipientType.HOUSEHOLD_HEAD
                ));
            } else {
                CurrentOwnerContactProjection primaryOwner = owners.stream()
                        .filter(CurrentOwnerContactProjection::primary)
                        .findFirst()
                        .orElse(null);
                if (primaryOwner != null) {
                    result.put(aptId, new NoticeRecipientDTO(
                            aptId,
                            apartment.code(),
                            activeHouseholdId,
                            primaryOwner.fullName(),
                            primaryOwner.phone(),
                            NoticeRecipientType.PRIMARY_OWNER
                    ));
                } else {
                    result.put(aptId, new NoticeRecipientDTO(
                            aptId,
                            apartment.code(),
                            activeHouseholdId,
                            null,
                            null,
                            null
                    ));
                }
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> findActiveHouseholdId(Long apartmentId) {
        if (apartmentId == null || !apartmentRepository.existsById(apartmentId)) {
            throw new NotFoundException("Không tìm thấy căn hộ");
        }
        return householdRepository.findActiveIdByApartmentId(apartmentId);
    }

    @Override
    @Transactional(readOnly = true)
    public Long getApartmentIdOfHousehold(Long householdId) {
        if (householdId == null) {
            throw new NotFoundException("Không tìm thấy hộ gia đình");
        }
        return householdRepository.findApartmentIdById(householdId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ gia đình"));
    }

    private static Set<Long> filterNonNullIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        return ids.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String resolveOwnerPhoneForResident(
            List<CurrentOwnerContactProjection> owners,
            Long residentId
    ) {
        String fallbackPhone = null;
        for (CurrentOwnerContactProjection owner : owners) {
            if (residentId.equals(owner.residentId()) && owner.phone() != null) {
                if (owner.primary()) {
                    return owner.phone();
                }
                if (fallbackPhone == null) {
                    fallbackPhone = owner.phone();
                }
            }
        }
        return fallbackPhone;
    }
}
