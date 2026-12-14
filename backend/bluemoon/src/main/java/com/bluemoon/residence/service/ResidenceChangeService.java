package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.FieldErrorItem;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.exception.RequestValidationException;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.dto.ResidenceChangeRequest;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
import com.bluemoon.residence.entity.Household;
import com.bluemoon.residence.entity.RelationToHead;
import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceChangeType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Write operations for residence change events ({@code POST /api/residents/{id}/changes}).
 */
@Service
public class ResidenceChangeService {

    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final AccountQueryService accountQueryService;
    private final ResidenceEventWriter eventWriter;

    public ResidenceChangeService(
            ResidentRepository residentRepository,
            HouseholdRepository householdRepository,
            AccountQueryService accountQueryService,
            ResidenceEventWriter eventWriter
    ) {
        this.residentRepository = residentRepository;
        this.householdRepository = householdRepository;
        this.accountQueryService = accountQueryService;
        this.eventWriter = eventWriter;
    }

    @Transactional
    public List<ResidenceChangeResponse> record(Long residentId, ResidenceChangeRequest request) {
        if (request.type() == ResidenceChangeType.HEAD_CHANGE) {
            throw new UnsupportedOperationException("HEAD_CHANGE is not implemented yet");
        }
        validateRequest(request);

        Resident resident = residentRepository.findById(residentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        if (resident.getStatus() != ResidentStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "RESIDENT_INACTIVE",
                    "Nhân khẩu không còn ở BlueMoon, không thể thay đổi"
            );
        }

        Household target = null;
        if (request.type() == ResidenceChangeType.TRANSFER) {
            target = resolveTransferTarget(resident, request);
        }

        List<ResidenceChange> recorded = eventWriter.leave(
                resident,
                request.type(),
                request.changeDate(),
                request.note(),
                target,
                request.relationToHead(),
                request.newHead()
        );
        return toResponses(recorded);
    }

    private void validateRequest(ResidenceChangeRequest request) {
        List<FieldErrorItem> errors = new ArrayList<>();
        if (eventWriter.isFuture(request.changeDate())) {
            errors.add(new FieldErrorItem("changeDate", "Ngày không được ở tương lai"));
        }
        ResidenceChangeType type = request.type();
        if (type == ResidenceChangeType.BIRTH || type == ResidenceChangeType.MOVE_IN) {
            errors.add(new FieldErrorItem("type", "Loại biến đổi không hợp lệ"));
        } else if (type == ResidenceChangeType.DEATH || type == ResidenceChangeType.MOVE_OUT) {
            if (request.toHouseholdId() != null) {
                errors.add(new FieldErrorItem("toHouseholdId", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
            if (request.relationToHead() != null) {
                errors.add(new FieldErrorItem("relationToHead", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
            if (request.relations() != null) {
                errors.add(new FieldErrorItem("relations", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
        } else if (type == ResidenceChangeType.TRANSFER) {
            if (request.toHouseholdId() == null) {
                errors.add(new FieldErrorItem("toHouseholdId", "Không được để trống"));
            }
            if (request.relationToHead() == null) {
                errors.add(new FieldErrorItem("relationToHead", "Vui lòng chọn quan hệ với chủ hộ"));
            }
            if (request.relations() != null) {
                errors.add(new FieldErrorItem("relations", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
        }
        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }

    private Household resolveTransferTarget(Resident resident, ResidenceChangeRequest request) {
        Long sourceId = resident.getHousehold().getId();
        Long targetId = request.toHouseholdId();

        if (sourceId.equals(targetId)) {
            eventWriter.requireActiveHousehold(sourceId);
            throw new BusinessRuleException("BUSINESS_RULE_VIOLATION", "Nhân khẩu đang ở hộ này");
        }

        // Lock both households in ascending ID order to avoid deadlocks on concurrent opposite transfers.
        Long firstId = Math.min(sourceId, targetId);
        Long secondId = Math.max(sourceId, targetId);
        Optional<Household> first = householdRepository.findWithLockById(firstId);
        Optional<Household> second = householdRepository.findWithLockById(secondId);

        Household source = (sourceId.equals(firstId) ? first : second)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        Household target = (targetId.equals(firstId) ? first : second)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));

        if (source.getMoveOutDate() != null || target.getMoveOutDate() != null) {
            throw new BusinessRuleException(
                    "HOUSEHOLD_ENDED",
                    "Hộ đã chuyển đi, không thể thay đổi"
            );
        }
        if (request.relationToHead() == RelationToHead.HEAD) {
            throw new BusinessRuleException(
                    "INVALID_RELATIONS",
                    "Đổi chủ hộ phải dùng thao tác đổi chủ hộ"
            );
        }
        eventWriter.requireNotBefore(request.changeDate(), target.getMoveInDate());
        return target;
    }

    private List<ResidenceChangeResponse> toResponses(List<ResidenceChange> changes) {
        Set<Long> accountIds = new HashSet<>();
        for (ResidenceChange change : changes) {
            if (change.getRecordedBy() != null) {
                accountIds.add(change.getRecordedBy());
            }
            if (change.getCorrectedBy() != null) {
                accountIds.add(change.getCorrectedBy());
            }
        }
        Map<Long, AccountSummaryDTO> accounts = accountIds.isEmpty()
                ? Map.of()
                : accountQueryService.getAccountSummaries(accountIds);
        return ResidenceChangeResponse.of(changes, accounts);
    }
}
