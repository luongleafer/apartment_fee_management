package com.bluemoon.residence.service;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.FieldErrorItem;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.CreateHouseholdRequest;
import com.bluemoon.residence.dto.HeadRequest;
import com.bluemoon.residence.dto.HouseholdDetailResponse;
import com.bluemoon.residence.dto.HouseholdResponse;
import com.bluemoon.residence.dto.MoveOutRequest;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdMemberCount;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read and write operations for households ({@code /api/households}).
 */
@Service
public class HouseholdService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("apartmentCode", "moveInDate");
    private static final Set<String> IGNORE_CASE_SORT_FIELDS = Set.of("apartmentCode");
    private static final Map<String, String> SORT_PROPERTY_MAPPING = Map.of("apartmentCode", "apartment.code");

    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidenceEventWriter eventWriter;

    public HouseholdService(
            HouseholdRepository householdRepository,
            ResidentRepository residentRepository,
            ApartmentRepository apartmentRepository,
            ResidenceEventWriter eventWriter
    ) {
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
        this.apartmentRepository = apartmentRepository;
        this.eventWriter = eventWriter;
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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdDetailResponse create(CreateHouseholdRequest request) {
        HeadRequest head = request.head();
        if (head.residentId() != null) {
            throw new UnsupportedOperationException("Existing resident as head is not implemented yet");
        }

        validateNewHeadCreateRequest(request, head);

        Apartment apartment = apartmentRepository.findById(request.apartmentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy căn hộ"));
        if (householdRepository.existsByApartmentIdAndMoveOutDateIsNull(apartment.getId())) {
            throw new ConflictException("Căn hộ đang có hộ ở");
        }

        eventWriter.requireNotBefore(request.moveInDate(), head.dateOfBirth());
        if (head.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.validateTemporaryResidenceDates(head.temporaryResidence(), request.moveInDate());
        }
        eventWriter.requireUniqueIdNumber(head.idNumber());

        Household household = new Household();
        household.setApartment(apartment);
        household.setMoveInDate(request.moveInDate());
        household = eventWriter.saveOrConflict(householdRepository, household);

        Resident headResident = eventWriter.newResident(
                household,
                new ResidenceEventWriter.PersonFields(
                        head.fullName(),
                        head.dateOfBirth(),
                        head.gender(),
                        head.idNumber()
                ),
                RelationToHead.HEAD,
                head.residenceType()
        );
        eventWriter.log(
                ResidenceChangeType.MOVE_IN,
                headResident,
                household,
                null,
                null,
                RelationToHead.HEAD,
                request.moveInDate(),
                request.note()
        );
        if (head.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.addTemporaryResidence(headResident, head.temporaryResidence(), request.moveInDate());
        }
        eventWriter.occupy(apartment);

        return HouseholdDetailResponse.of(household, List.of(headResident));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdDetailResponse moveOut(Long householdId, MoveOutRequest request) {
        eventWriter.requireNotFuture(request.moveOutDate(), "moveOutDate");
        Household household = eventWriter.requireActiveHousehold(householdId);
        List<Resident> activeMembers = residentRepository.findByHouseholdIdAndStatus(
                householdId,
                ResidentStatus.ACTIVE
        );
        eventWriter.endHousehold(household, request.moveOutDate());
        for (Resident member : activeMembers) {
            member.setStatus(ResidentStatus.MOVED_OUT);
            eventWriter.log(
                    ResidenceChangeType.MOVE_OUT,
                    member,
                    household,
                    null,
                    null,
                    null,
                    request.moveOutDate(),
                    request.note()
            );
        }
        eventWriter.flushOrConflict();
        return HouseholdDetailResponse.of(household, List.of());
    }

    private void validateNewHeadCreateRequest(CreateHouseholdRequest request, HeadRequest head) {
        List<FieldErrorItem> errors = new ArrayList<>();
        if (eventWriter.isFuture(request.moveInDate())) {
            errors.add(new FieldErrorItem("moveInDate", "Ngày không được ở tương lai"));
        }
        if (head.newHead() != null) {
            errors.add(new FieldErrorItem("head.newHead", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (head.fullName() == null) {
            errors.add(new FieldErrorItem("head.fullName", "Không được để trống"));
        }
        if (head.dateOfBirth() == null) {
            errors.add(new FieldErrorItem("head.dateOfBirth", "Không được để trống"));
        } else if (eventWriter.isFuture(head.dateOfBirth())) {
            errors.add(new FieldErrorItem("head.dateOfBirth", "Ngày sinh không được ở tương lai"));
        }
        if (head.gender() == null) {
            errors.add(new FieldErrorItem("head.gender", "Vui lòng chọn giới tính"));
        }
        if (head.residenceType() == null) {
            errors.add(new FieldErrorItem("head.residenceType", "Vui lòng chọn loại cư trú"));
        } else {
            eventWriter.validateTemporaryResidenceInput(
                    head.residenceType(),
                    head.temporaryResidence(),
                    "head.temporaryResidence",
                    errors
            );
        }
        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }
}
