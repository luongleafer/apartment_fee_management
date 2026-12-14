package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.CreateTempResidenceRequest;
import com.bluemoon.residence.dto.TempResidenceResponse;
import com.bluemoon.residence.dto.TemporaryResidenceInput;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.entity.TempResidence;
import com.bluemoon.residence.repository.HouseholdRepository;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import com.bluemoon.residence.repository.TempResidenceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Read and write operations for temporary residence registrations ({@code /api/temp-residences}).
 */
@Service
public class TempRegistrationService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("fromDate", "toDate");

    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;
    private final ResidenceChangeRepository residenceChangeRepository;
    private final TempResidenceRepository tempResidenceRepository;
    private final ResidenceEventWriter eventWriter;
    private final Clock clock;

    public TempRegistrationService(
            HouseholdRepository householdRepository,
            ResidentRepository residentRepository,
            ResidenceChangeRepository residenceChangeRepository,
            TempResidenceRepository tempResidenceRepository,
            ResidenceEventWriter eventWriter,
            Clock clock
    ) {
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
        this.residenceChangeRepository = residenceChangeRepository;
        this.tempResidenceRepository = tempResidenceRepository;
        this.eventWriter = eventWriter;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TempResidenceResponse createTempResidence(CreateTempResidenceRequest request) {
        Resident resident = lockActiveResident(request.residentId());
        if (resident.getResidenceType() != ResidenceType.TEMPORARY) {
            throw new BusinessRuleException(
                    "BUSINESS_RULE_VIOLATION",
                    "Nhân khẩu thường trú không đăng ký tạm trú"
            );
        }

        TemporaryResidenceInput input = new TemporaryResidenceInput(
                request.fromDate(),
                request.toDate(),
                request.reason()
        );
        LocalDate latestEntryDate = residenceChangeRepository
                .findLatestEntryDateOfResident(resident.getId())
                .orElse(null);
        eventWriter.validateTemporaryResidenceDates(input, latestEntryDate);
        TempResidence saved = eventWriter.addTemporaryResidence(resident, input, latestEntryDate);
        return TempResidenceResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<TempResidenceResponse> listTempResidences(
            Long residentId,
            Long householdId,
            Boolean current,
            Pageable pageable
    ) {
        Pageable effectivePageable = ResidenceQuerySupport.normalizePageable(
                pageable,
                ALLOWED_SORT_FIELDS,
                Set.of(),
                "fromDate",
                Sort.Direction.DESC,
                Map.of()
        );
        LocalDate activeOn = Boolean.TRUE.equals(current) ? LocalDate.now(clock) : null;
        Page<TempResidence> page = tempResidenceRepository.search(
                residentId,
                householdId,
                activeOn,
                effectivePageable
        );
        return PageResponse.of(page, TempResidenceResponse::from);
    }

    private Resident lockActiveResident(Long residentId) {
        // Fetch only household_id first so Resident is not cached in the persistence context before locking;
        // findWithLockById below then loads the latest committed Resident row after acquiring the household lock.
        Long householdId = residentRepository.findHouseholdIdById(residentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân khẩu"));
        householdRepository.findWithLockById(householdId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy hộ"));
        Resident resident = residentRepository.findWithLockById(residentId)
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
        return resident;
    }
}
