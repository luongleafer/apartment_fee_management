package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.FieldErrorItem;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.dto.AddResidentRequest;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
import com.bluemoon.residence.dto.ResidentResponse;
import com.bluemoon.residence.dto.UpdateResidentRequest;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Read and write operations for residents and residence change history ({@code /api/residents}).
 */
@Service
public class ResidentService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("fullName", "dateOfBirth");
    private static final Set<String> IGNORE_CASE_SORT_FIELDS = Set.of("fullName");

    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;
    private final ResidenceChangeRepository residenceChangeRepository;
    private final AccountQueryService accountQueryService;
    private final ResidenceEventWriter eventWriter;

    public ResidentService(
            HouseholdRepository householdRepository,
            ResidentRepository residentRepository,
            ResidenceChangeRepository residenceChangeRepository,
            AccountQueryService accountQueryService,
            ResidenceEventWriter eventWriter
    ) {
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
        this.residenceChangeRepository = residenceChangeRepository;
        this.accountQueryService = accountQueryService;
        this.eventWriter = eventWriter;
    }

    @Transactional(readOnly = true)
    public PageResponse<ResidentResponse> list(
            String keyword,
            Long householdId,
            Long apartmentId,
            ResidentStatus status,
            ResidenceType residenceType,
            Pageable pageable
    ) {
        Pageable effectivePageable = ResidenceQuerySupport.normalizePageable(
                pageable,
                ALLOWED_SORT_FIELDS,
                IGNORE_CASE_SORT_FIELDS,
                "fullName",
                Map.of()
        );
        String pattern = ResidenceQuerySupport.toLikePattern(keyword);
        Page<Resident> page = residentRepository.search(
                pattern,
                householdId,
                apartmentId,
                status,
                residenceType,
                effectivePageable
        );
        return PageResponse.of(page, ResidentResponse::of);
    }

    @Transactional(readOnly = true)
    public ResidentResponse get(Long id) {
        Resident resident = residentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        return ResidentResponse.of(resident);
    }

    @Transactional(readOnly = true)
    public List<ResidenceChangeResponse> listChanges(Long residentId) {
        if (!residentRepository.existsById(residentId)) {
            throw new NotFoundException("Không tìm thấy nhân khẩu");
        }
        List<ResidenceChange> changes = residenceChangeRepository
                .findByResidentIdOrderByChangeDateDescIdDesc(residentId);
        if (changes.isEmpty()) {
            return List.of();
        }
        Set<Long> accountIds = new HashSet<>();
        for (ResidenceChange change : changes) {
            if (change.getRecordedBy() != null) {
                accountIds.add(change.getRecordedBy());
            }
            if (change.getCorrectedBy() != null) {
                accountIds.add(change.getCorrectedBy());
            }
        }
        Map<Long, AccountSummaryDTO> accounts = accountQueryService.getAccountSummaries(accountIds);
        return ResidenceChangeResponse.of(changes, accounts);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResidentResponse add(Long householdId, AddResidentRequest request) {
        if (request.residentId() != null) {
            return addExistingResident(householdId, request);
        }

        validateNewResidentAddRequest(request);

        Household household = eventWriter.requireActiveHousehold(householdId);
        if (request.relationToHead() == RelationToHead.HEAD) {
            throw new BusinessRuleException(
                    "INVALID_RELATIONS",
                    "Đổi chủ hộ phải dùng thao tác đổi chủ hộ"
            );
        }

        LocalDate effectiveChangeDate;
        if (request.changeType() == ResidenceChangeType.BIRTH) {
            effectiveChangeDate = request.dateOfBirth();
            eventWriter.requireNotBefore(effectiveChangeDate, household.getMoveInDate());
        } else {
            effectiveChangeDate = request.changeDate();
            eventWriter.requireNotBefore(effectiveChangeDate, request.dateOfBirth());
            eventWriter.requireNotBefore(effectiveChangeDate, household.getMoveInDate());
        }

        if (request.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.validateTemporaryResidenceDates(request.temporaryResidence(), effectiveChangeDate);
        }

        Resident resident = eventWriter.newResident(
                household,
                new ResidenceEventWriter.PersonFields(
                        request.fullName(),
                        request.dateOfBirth(),
                        request.gender(),
                        request.idNumber()
                ),
                request.relationToHead(),
                request.residenceType()
        );
        eventWriter.log(
                request.changeType(),
                resident,
                household,
                null,
                null,
                request.relationToHead(),
                effectiveChangeDate,
                request.note()
        );
        if (request.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.addTemporaryResidence(resident, request.temporaryResidence(), effectiveChangeDate);
        }

        return ResidentResponse.of(resident);
    }

    private ResidentResponse addExistingResident(Long householdId, AddResidentRequest request) {
        validateExistingResidentAddRequest(request);

        // Fetch only household_id first so Resident is not cached in the persistence context before locking;
        // findWithLockById below then loads the latest committed Resident row after acquiring household locks.
        Long oldHouseholdId = residentRepository.findHouseholdIdById(request.residentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));

        Optional<Household> targetOpt;
        if (householdId.equals(oldHouseholdId)) {
            targetOpt = householdRepository.findWithLockById(householdId);
        } else {
            // Lock both households in ascending ID order to avoid deadlocks with concurrent operations.
            Long firstId = Math.min(householdId, oldHouseholdId);
            Long secondId = Math.max(householdId, oldHouseholdId);
            Optional<Household> first = householdRepository.findWithLockById(firstId);
            Optional<Household> second = householdRepository.findWithLockById(secondId);
            targetOpt = householdId.equals(firstId) ? first : second;
        }

        Resident resident = residentRepository.findWithLockById(request.residentId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        if (!Objects.equals(resident.getHousehold().getId(), oldHouseholdId)) {
            throw new ConflictException(ResidenceEventWriter.CONCURRENT_MODIFICATION_MESSAGE);
        }

        Household target = targetOpt
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        if (target.getMoveOutDate() != null) {
            throw new BusinessRuleException(
                    "HOUSEHOLD_ENDED",
                    "Hộ đã chuyển đi, không thể thay đổi"
            );
        }

        if (resident.getStatus() == ResidentStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "BUSINESS_RULE_VIOLATION",
                    "Nhân khẩu đang ở BlueMoon, hãy dùng chuyển hộ"
            );
        }
        if (resident.getStatus() == ResidentStatus.DECEASED) {
            throw new BusinessRuleException("BUSINESS_RULE_VIOLATION", "Nhân khẩu đã mất");
        }
        if (request.relationToHead() == RelationToHead.HEAD) {
            throw new BusinessRuleException(
                    "INVALID_RELATIONS",
                    "Đổi chủ hộ phải dùng thao tác đổi chủ hộ"
            );
        }

        LocalDate changeDate = request.changeDate();
        eventWriter.requireNotBefore(changeDate, resident.getDateOfBirth());
        eventWriter.requireNotBefore(changeDate, target.getMoveInDate());
        eventWriter.requireNotBeforeLatestChange(resident.getId(), changeDate);
        if (request.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.validateTemporaryResidenceDates(request.temporaryResidence(), changeDate);
        }

        resident.setHousehold(target);
        resident.setRelationToHead(request.relationToHead());
        resident.setResidenceType(request.residenceType());
        resident.setStatus(ResidentStatus.ACTIVE);
        eventWriter.flushOrConflict();

        eventWriter.log(
                ResidenceChangeType.MOVE_IN,
                resident,
                target,
                null,
                null,
                request.relationToHead(),
                changeDate,
                request.note()
        );
        if (request.residenceType() == ResidenceType.TEMPORARY) {
            eventWriter.addTemporaryResidence(resident, request.temporaryResidence(), changeDate);
        }

        return ResidentResponse.of(resident);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ResidentResponse update(Long id, UpdateResidentRequest request) {
        if (eventWriter.isFuture(request.dateOfBirth())) {
            throw new RequestValidationException("dateOfBirth", "Ngày sinh không được ở tương lai");
        }

        // Fetch only household_id first so Resident is not cached in the persistence context before locking;
        // findWithLockById below then loads the latest committed Resident row after acquiring the household lock.
        Long householdId = residentRepository.findHouseholdIdById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        Household household = householdRepository.findWithLockById(householdId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        Resident resident = residentRepository.findWithLockById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        if (!Objects.equals(resident.getHousehold().getId(), householdId)) {
            throw new ConflictException(ResidenceEventWriter.CONCURRENT_MODIFICATION_MESSAGE);
        }
        if (resident.getStatus() != ResidentStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "RESIDENT_INACTIVE",
                    "Nhân khẩu không còn ở BlueMoon, không thể thay đổi"
            );
        }
        if (household.getMoveOutDate() != null) {
            throw new BusinessRuleException(
                    "HOUSEHOLD_ENDED",
                    "Hộ đã chuyển đi, không thể thay đổi"
            );
        }

        boolean wasHead = resident.getRelationToHead() == RelationToHead.HEAD;
        boolean willBeHead = request.relationToHead() == RelationToHead.HEAD;
        if (wasHead != willBeHead) {
            throw new BusinessRuleException(
                    "INVALID_RELATIONS",
                    "Đổi chủ hộ phải dùng thao tác đổi chủ hộ"
            );
        }

        if (request.idNumber() != null && residentRepository.existsByIdNumberAndIdNot(request.idNumber(), id)) {
            throw new ConflictException("CCCD đã tồn tại");
        }

        ResidenceChange birthRow = null;
        if (!Objects.equals(request.dateOfBirth(), resident.getDateOfBirth())) {
            LocalDate earliestOtherChange = residenceChangeRepository
                    .findEarliestChangeDateOfResidentExcludingType(id, ResidenceChangeType.BIRTH)
                    .orElse(null);
            eventWriter.requireNotAfter(request.dateOfBirth(), earliestOtherChange);

            birthRow = residenceChangeRepository
                    .findFirstByResidentIdAndType(id, ResidenceChangeType.BIRTH)
                    .orElse(null);
            if (birthRow != null) {
                eventWriter.requireNotBefore(request.dateOfBirth(), birthRow.getHousehold().getMoveInDate());
            }
        }

        resident.setFullName(request.fullName());
        resident.setDateOfBirth(request.dateOfBirth());
        resident.setGender(request.gender());
        resident.setIdNumber(request.idNumber());
        resident.setRelationToHead(request.relationToHead());
        if (birthRow != null) {
            eventWriter.correctChangeDate(birthRow, request.dateOfBirth());
        }
        eventWriter.flushOrConflict();

        return ResidentResponse.of(resident);
    }

    private void validateExistingResidentAddRequest(AddResidentRequest request) {
        List<FieldErrorItem> errors = new ArrayList<>();
        if (request.fullName() != null) {
            errors.add(new FieldErrorItem("fullName", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (request.dateOfBirth() != null) {
            errors.add(new FieldErrorItem("dateOfBirth", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (request.gender() != null) {
            errors.add(new FieldErrorItem("gender", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (request.idNumber() != null) {
            errors.add(new FieldErrorItem("idNumber", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
        }
        if (request.changeType() != ResidenceChangeType.MOVE_IN) {
            errors.add(new FieldErrorItem("changeType", "Loại biến đổi không hợp lệ"));
        } else {
            if (request.changeDate() == null) {
                errors.add(new FieldErrorItem("changeDate", "Không được để trống"));
            } else if (eventWriter.isFuture(request.changeDate())) {
                errors.add(new FieldErrorItem("changeDate", "Ngày không được ở tương lai"));
            }
        }
        eventWriter.validateTemporaryResidenceInput(
                request.residenceType(),
                request.temporaryResidence(),
                "temporaryResidence",
                errors
        );
        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }

    private void validateNewResidentAddRequest(AddResidentRequest request) {
        List<FieldErrorItem> errors = new ArrayList<>();
        if (request.fullName() == null) {
            errors.add(new FieldErrorItem("fullName", "Không được để trống"));
        }
        if (request.dateOfBirth() == null) {
            errors.add(new FieldErrorItem("dateOfBirth", "Không được để trống"));
        } else if (eventWriter.isFuture(request.dateOfBirth())) {
            errors.add(new FieldErrorItem("dateOfBirth", "Ngày sinh không được ở tương lai"));
        }
        if (request.gender() == null) {
            errors.add(new FieldErrorItem("gender", "Vui lòng chọn giới tính"));
        }
        if (request.changeType() != ResidenceChangeType.BIRTH && request.changeType() != ResidenceChangeType.MOVE_IN) {
            errors.add(new FieldErrorItem("changeType", "Loại biến đổi không hợp lệ"));
        } else if (request.changeType() == ResidenceChangeType.BIRTH) {
            if (request.changeDate() != null) {
                errors.add(new FieldErrorItem("changeDate", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
        } else {
            if (request.changeDate() == null) {
                errors.add(new FieldErrorItem("changeDate", "Không được để trống"));
            } else if (eventWriter.isFuture(request.changeDate())) {
                errors.add(new FieldErrorItem("changeDate", "Ngày không được ở tương lai"));
            }
        }
        eventWriter.validateTemporaryResidenceInput(
                request.residenceType(),
                request.temporaryResidence(),
                "temporaryResidence",
                errors
        );
        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }
}
