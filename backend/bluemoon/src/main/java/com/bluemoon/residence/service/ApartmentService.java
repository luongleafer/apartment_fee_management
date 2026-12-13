package com.bluemoon.residence.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.ApartmentDetailResponse;
import com.bluemoon.residence.dto.ApartmentResponse;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read operations for apartments ({@code GET /api/apartments}, {@code GET /api/apartments/{id}},
 * {@code GET /api/apartments/floors}).
 */
@Service
public class ApartmentService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("code", "floor", "areaM2");

    private final ApartmentRepository apartmentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;

    public ApartmentService(
            ApartmentRepository apartmentRepository,
            ApartmentOwnerRepository apartmentOwnerRepository
    ) {
        this.apartmentRepository = apartmentRepository;
        this.apartmentOwnerRepository = apartmentOwnerRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<ApartmentResponse> list(
            String keyword,
            Integer floor,
            ApartmentStatus status,
            ApartmentType type,
            Pageable pageable
    ) {
        Pageable effectivePageable = normalizePageable(pageable);
        String pattern = toLikePattern(keyword);
        Page<Apartment> page = apartmentRepository.search(pattern, floor, status, type, effectivePageable);
        if (page.isEmpty()) {
            return PageResponse.of(page, apartment -> ApartmentResponse.of(apartment, null));
        }
        List<Long> apartmentIds = page.getContent().stream()
                .map(Apartment::getId)
                .toList();
        Map<Long, ApartmentOwner> primaryOwnerByApartmentId = apartmentOwnerRepository
                .findCurrentPrimaryOwnersByApartmentIds(apartmentIds)
                .stream()
                .collect(Collectors.toMap(
                        owner -> owner.getApartment().getId(),
                        Function.identity()
                ));
        return PageResponse.of(
                page,
                apartment -> ApartmentResponse.of(apartment, primaryOwnerByApartmentId.get(apartment.getId()))
        );
    }

    @Transactional(readOnly = true)
    public ApartmentDetailResponse get(Long id) {
        Apartment apartment = apartmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy căn hộ"));
        List<ApartmentOwner> currentOwners = apartmentOwnerRepository.findByApartmentIdAndToDateIsNull(id);
        return ApartmentDetailResponse.of(apartment, currentOwners);
    }

    @Transactional(readOnly = true)
    public List<Integer> floors() {
        return apartmentRepository.findDistinctFloors();
    }

    private Pageable normalizePageable(Pageable pageable) {
        Sort clientSort = pageable.getSort();
        for (Sort.Order order : clientSort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
            }
        }
        Sort baseSort = clientSort.isUnsorted()
                ? Sort.by(Sort.Order.asc("code"))
                : clientSort;
        Sort effectiveSort = baseSort.and(Sort.by(Sort.Order.asc("id")));
        if (pageable.isUnpaged()) {
            return Pageable.unpaged(effectiveSort);
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), effectiveSort);
    }

    private String toLikePattern(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String escaped = trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
