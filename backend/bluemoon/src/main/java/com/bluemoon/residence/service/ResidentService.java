package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.FieldErrorItem;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.dto.AddResidentRequest;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
import com.bluemoon.residence.dto.ResidentResponse;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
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
import java.util.Set;

/**
 * Read and write operations for residents and residence change history ({@code /api/residents}).
 */
@Service
public class ResidentService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("fullName", "dateOfBirth");
    private static final Set<String> IGNORE_CASE_SORT_FIELDS = Set.of("fullName");

    private final ResidentRepository residentRepository;
    private final ResidenceChangeRepository residenceChangeRepository;
    private final AccountQueryService accountQueryService;
    private final ResidenceEventWriter eventWriter;

    public ResidentService(
            ResidentRepository residentRepository,
            ResidenceChangeRepository residenceChangeRepository,
            AccountQueryService accountQueryService,
            ResidenceEventWriter eventWriter
    ) {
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
            throw new UnsupportedOperationException("Adding an existing resident is not implemented yet");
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
