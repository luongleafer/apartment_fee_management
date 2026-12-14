package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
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
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<ResidenceChangeResponse> record(Long residentId, ResidenceChangeRequest request) {
        validateRequest(request);

        // Fetch only household_id first so Resident is not cached in the persistence context before locking;
        // findWithLockById below then loads the latest committed Resident row after acquiring household locks.
        Long sourceHouseholdId = residentRepository.findHouseholdIdById(residentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));

        LockedHouseholds locked = lockHouseholds(sourceHouseholdId, request);

        Resident resident = residentRepository.findWithLockById(residentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        if (resident.getStatus() != ResidentStatus.ACTIVE) {
            throw new BusinessRuleException(
                    "RESIDENT_INACTIVE",
                    "Nhân khẩu không còn ở BlueMoon, không thể thay đổi"
            );
        }
        if (!Objects.equals(resident.getHousehold().getId(), sourceHouseholdId)) {
            throw new ConflictException(ResidenceEventWriter.CONCURRENT_MODIFICATION_MESSAGE);
        }

        Household source = locked.source()
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        if (source.getMoveOutDate() != null) {
            throw new BusinessRuleException(
                    "HOUSEHOLD_ENDED",
                    "Hộ đã chuyển đi, không thể thay đổi"
            );
        }

        if (request.type() == ResidenceChangeType.HEAD_CHANGE) {
            ResidenceChange recorded = eventWriter.changeHeadLocked(
                    source,
                    resident,
                    request.relations(),
                    request.changeDate(),
                    request.note()
            );
            return toResponses(List.of(recorded));
        }

        Household target = null;
        if (request.type() == ResidenceChangeType.TRANSFER) {
            target = validateTransferTarget(sourceHouseholdId, locked.target(), request);
        }

        List<ResidenceChange> recorded = eventWriter.leaveLocked(
                source,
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

    private record LockedHouseholds(Optional<Household> source, Optional<Household> target) {
    }

    private LockedHouseholds lockHouseholds(Long sourceId, ResidenceChangeRequest request) {
        if (request.type() != ResidenceChangeType.TRANSFER) {
            return new LockedHouseholds(householdRepository.findWithLockById(sourceId), Optional.empty());
        }
        Long targetId = request.toHouseholdId();
        if (sourceId.equals(targetId)) {
            Optional<Household> source = householdRepository.findWithLockById(sourceId);
            return new LockedHouseholds(source, source);
        }
        // Lock both households in ascending ID order to avoid deadlocks on concurrent opposite transfers.
        Long firstId = Math.min(sourceId, targetId);
        Long secondId = Math.max(sourceId, targetId);
        Optional<Household> first = householdRepository.findWithLockById(firstId);
        Optional<Household> second = householdRepository.findWithLockById(secondId);
        Optional<Household> source = sourceId.equals(firstId) ? first : second;
        Optional<Household> target = targetId.equals(firstId) ? first : second;
        return new LockedHouseholds(source, target);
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
        } else if (type == ResidenceChangeType.HEAD_CHANGE) {
            if (request.toHouseholdId() != null) {
                errors.add(new FieldErrorItem("toHouseholdId", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
            if (request.relationToHead() != null) {
                errors.add(new FieldErrorItem("relationToHead", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
            if (request.newHead() != null) {
                errors.add(new FieldErrorItem("newHead", ResidenceEventWriter.FIELD_NOT_APPLICABLE_MESSAGE));
            }
            if (request.relations() == null) {
                errors.add(new FieldErrorItem("relations", "Không được để trống"));
            }
        }
        if (!errors.isEmpty()) {
            throw new RequestValidationException(errors);
        }
    }

    private Household validateTransferTarget(
            Long sourceId,
            Optional<Household> targetOpt,
            ResidenceChangeRequest request
    ) {
        if (sourceId.equals(request.toHouseholdId())) {
            throw new BusinessRuleException("BUSINESS_RULE_VIOLATION", "Nhân khẩu đang ở hộ này");
        }
        Household target = targetOpt
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        if (target.getMoveOutDate() != null) {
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
