package com.bluemoon.residence.service;

import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.residence.dto.ResidenceChangeResponse;
import com.bluemoon.residence.dto.ResidentResponse;
import com.bluemoon.residence.entity.ResidenceChange;
import com.bluemoon.residence.entity.ResidenceType;
import com.bluemoon.residence.entity.Resident;
import com.bluemoon.residence.entity.ResidentStatus;
import com.bluemoon.residence.repository.ResidenceChangeRepository;
import com.bluemoon.residence.repository.ResidentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read operations for residents and residence change history ({@code /api/residents}).
 */
@Service
public class ResidentService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("fullName", "dateOfBirth");
    private static final Set<String> IGNORE_CASE_SORT_FIELDS = Set.of("fullName");

    private final ResidentRepository residentRepository;
    private final ResidenceChangeRepository residenceChangeRepository;
    private final AccountQueryService accountQueryService;

    public ResidentService(
            ResidentRepository residentRepository,
            ResidenceChangeRepository residenceChangeRepository,
            AccountQueryService accountQueryService
    ) {
        this.residentRepository = residentRepository;
        this.residenceChangeRepository = residenceChangeRepository;
        this.accountQueryService = accountQueryService;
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
}
