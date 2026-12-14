package com.bluemoon.residence.service;

import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.HouseholdDetailResponse;
import com.bluemoon.residence.dto.HouseholdResponse;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.HouseholdMemberCount;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read operations for households ({@code /api/households}).
 */
@Service
public class HouseholdService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("apartmentCode", "moveInDate");
    private static final Set<String> IGNORE_CASE_SORT_FIELDS = Set.of("apartmentCode");
    private static final Map<String, String> SORT_PROPERTY_MAPPING = Map.of("apartmentCode", "apartment.code");

    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;

    public HouseholdService(HouseholdRepository householdRepository, ResidentRepository residentRepository) {
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<HouseholdResponse> list(
            String keyword,
            Long apartmentId,
            Boolean active,
            Pageable pageable
    ) {
        Pageable effectivePageable = ResidenceQuerySupport.normalizePageable(
                pageable,
                ALLOWED_SORT_FIELDS,
                IGNORE_CASE_SORT_FIELDS,
                "apartmentCode",
                SORT_PROPERTY_MAPPING
        );
        String pattern = ResidenceQuerySupport.toLikePattern(keyword);
        Page<Household> page = householdRepository.search(pattern, apartmentId, active, effectivePageable);
        if (page.isEmpty()) {
            return PageResponse.of(page, household -> HouseholdResponse.of(household, null, 0L));
        }

        List<Long> householdIds = page.getContent().stream()
                .map(Household::getId)
                .toList();
        Map<Long, Resident> headByHouseholdId = residentRepository
                .findByHouseholdIdInAndRelationToHeadAndStatus(
                        householdIds,
                        RelationToHead.HEAD,
                        ResidentStatus.ACTIVE
                )
                .stream()
                .collect(Collectors.toMap(
                        resident -> resident.getHousehold().getId(),
                        Function.identity()
                ));
        Map<Long, Long> activeCountByHouseholdId = residentRepository
                .countByHouseholdIds(householdIds, ResidentStatus.ACTIVE)
                .stream()
                .collect(Collectors.toMap(
                        HouseholdMemberCount::householdId,
                        HouseholdMemberCount::count
                ));

        return PageResponse.of(
                page,
                household -> HouseholdResponse.of(
                        household,
                        headByHouseholdId.get(household.getId()),
                        activeCountByHouseholdId.getOrDefault(household.getId(), 0L)
                )
        );
    }

    @Transactional(readOnly = true)
    public HouseholdDetailResponse get(Long id) {
        Household household = householdRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        List<Resident> activeMembers = household.getMoveOutDate() != null
                ? List.of()
                : residentRepository.findByHouseholdIdAndStatus(id, ResidentStatus.ACTIVE);
        return HouseholdDetailResponse.of(household, activeMembers);
    }
}
