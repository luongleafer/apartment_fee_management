package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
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
import com.bluemoon.residence.dto.UpdateHouseholdRequest;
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
import java.util.Objects;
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

        List<Long> activeHouseholdIds = page.getContent().stream()
                .filter(household -> household.getMoveOutDate() == null)
                .map(Household::getId)
                .toList();
        Map<Long, Resident> headByHouseholdId = activeHouseholdIds.isEmpty()
                ? Map.of()
                : residentRepository
                        .findByHouseholdIdInAndRelationToHeadAndStatus(
                                activeHouseholdIds,
                                RelationToHead.HEAD,
                                ResidentStatus.ACTIVE
                        )
                        .stream()
                        .collect(Collectors.toMap(
                                resident -> resident.getHousehold().getId(),
                                Function.identity()
                        ));
        Map<Long, Long> activeCountByHouseholdId = activeHouseholdIds.isEmpty()
                ? Map.of()
                : residentRepository
                        .countByHouseholdIds(activeHouseholdIds, ResidentStatus.ACTIVE)
                        .stream()
                        .collect(Collectors.toMap(
                                HouseholdMemberCount::householdId,
                                HouseholdMemberCount::count
                        ));

        return PageResponse.of(
                page,
                household -> household.getMoveOutDate() != null
                        ? HouseholdResponse.of(household, null, 0L)
                        : HouseholdResponse.of(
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
            return createWithExistingHead(request, head);
        }

        validateNewHeadCreateRequest(request, head);

        Apartment apartment = requireVacantApartment(request.apartmentId());

        eventWriter.requireNotBefore(request.moveInDate(), head.dateOfBirth());
        eventWriter.requireNotBeforeLatestMoveOut(apartment.getId(), request.moveInDate());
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

    private HouseholdDetailResponse createWithExistingHead(CreateHouseholdRequest request, HeadRequest head) {
        validateExistingHeadPreLock(request, head);

        // Fetch only household_id first so Resident is not cached in the persistence context before locking;
        // findWithLockById below then loads the latest committed Resident row after acquiring the household lock.
        Long oldHouseholdId = residentRepository.findHouseholdIdById(head.residentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        Household oldHousehold = householdRepository.findWithLockById(oldHouseholdId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        Resident resident = residentRepository.findWithLockById(head.residentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        if (!Objects.equals(resident.getHousehold().getId(), oldHouseholdId)) {
            throw new ConflictException(ResidenceEventWriter.CONCURRENT_MODIFICATION_MESSAGE);
        }

        if (resident.getStatus() == ResidentStatus.DECEASED) {
            throw new BusinessRuleException("BUSINESS_RULE_VIOLATION", "Nhân khẩu đã mất");
        }

        if (resident.getStatus() == ResidentStatus.ACTIVE) {
            List<FieldErrorItem> errors = new ArrayList<>();
            if (head.residenceType() != null) {
                errors.add(new FieldErrorItem("head.residenceType", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
            if (head.temporaryResidence() != null) {
                errors.add(new FieldErrorItem(
                        "head.temporaryResidence",
                        ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE
                ));
            }
            if (resident.getRelationToHead() != RelationToHead.HEAD && head.newHead() != null) {
                errors.add(new FieldErrorItem("head.newHead", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
            if (!errors.isEmpty()) {
                throw new RequestValidationException(errors);
            }
            if (oldHousehold.getMoveOutDate() != null) {
                throw new BusinessRuleException("HOUSEHOLD_ENDED", "Hộ đã chuyển đi, không thể thay đổi");
            }

            Apartment apartment = requireVacantApartment(request.apartmentId());
            eventWriter.requireNotBeforeLatestChange(resident.getId(), request.moveInDate());
            eventWriter.requireNotBeforeLatestMoveOut(apartment.getId(), request.moveInDate());

            Household household = new Household();
            household.setApartment(apartment);
            household.setMoveInDate(request.moveInDate());
            household = eventWriter.saveOrConflict(householdRepository, household);

            eventWriter.leaveLocked(
                    oldHousehold,
                    resident,
                    ResidenceChangeType.TRANSFER,
                    request.moveInDate(),
                    request.note(),
                    household,
                    RelationToHead.HEAD,
                    head.newHead(),
                    "head.newHead"
            );
            eventWriter.occupy(apartment);
            return HouseholdDetailResponse.of(household, List.of(resident));
        }

        // ResidentStatus.MOVED_OUT: old household may already be ended, which is normal.
        List<FieldErrorItem> errors = new ArrayList<>();
        if (head.newHead() != null) {
            errors.add(new FieldErrorItem("head.newHead", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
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

        Apartment apartment = requireVacantApartment(request.apartmentId());
        eventWriter.requireNotBefore(request.moveInDate(), resident.getDateOfBirth());
        eventWriter.requireNotBeforeLatestChange(resident.getId(), request.moveInDate());
        eventWriter.requireNotBeforeLatestMoveOut(apartment.getId(), request.moveInDate());
        if (head.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.validateTemporaryResidenceDates(head.temporaryResidence(), request.moveInDate());
        }

        Household household = new Household();
        household.setApartment(apartment);
        household.setMoveInDate(request.moveInDate());
        household = eventWriter.saveOrConflict(householdRepository, household);

        resident.setHousehold(household);
        resident.setRelationToHead(RelationToHead.HEAD);
        resident.setResidenceType(head.residenceType());
        resident.setStatus(ResidentStatus.ACTIVE);
        eventWriter.flushOrConflict();

        eventWriter.log(
                ResidenceChangeType.MOVE_IN,
                resident,
                household,
                null,
                null,
                RelationToHead.HEAD,
                request.moveInDate(),
                request.note()
        );
        if (head.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.addTemporaryResidence(resident, head.temporaryResidence(), request.moveInDate());
        }
        eventWriter.occupy(apartment);
        return HouseholdDetailResponse.of(household, List.of(resident));
    }

    private Apartment requireVacantApartment(Long apartmentId) {
        Apartment apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy căn hộ"));
        if (householdRepository.existsByApartmentIdAndMoveOutDateIsNull(apartment.getId())) {
            throw new ConflictException("Căn hộ đang có hộ ở");
        }
        return apartment;
    }

    private void validateExistingHeadPreLock(CreateHouseholdRequest request, HeadRequest head) {
        List<FieldErrorItem> errors = new ArrayList<>();
        if (eventWriter.isFuture(request.moveInDate())) {
            errors.add(new FieldErrorItem("moveInDate", "Ngày không được ở tương lai"));
        }
        if (head.fullName() != null) {
            errors.add(new FieldErrorItem("head.fullName", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (head.dateOfBirth() != null) {
            errors.add(new FieldErrorItem("head.dateOfBirth", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (head.gender() != null) {
            errors.add(new FieldErrorItem("head.gender", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (head.idNumber() != null) {
            errors.add(new FieldErrorItem("head.idNumber", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdDetailResponse updateMoveInDate(Long id, UpdateHouseholdRequest request) {
        eventWriter.requireNotFuture(request.moveInDate(), "moveInDate");
        Household household = eventWriter.requireActiveHousehold(id);
        eventWriter.updateMoveInDateLocked(household, request.moveInDate());
        List<Resident> activeMembers = residentRepository.findByHouseholdIdAndStatus(id, ResidentStatus.ACTIVE);
        return HouseholdDetailResponse.of(household, activeMembers);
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
