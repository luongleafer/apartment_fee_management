package com.bluemoon.residence.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.residence.dto.ApartmentDetailResponse;
import com.bluemoon.residence.dto.ApartmentResponse;
import com.bluemoon.residence.dto.CreateApartmentRequest;
import com.bluemoon.residence.dto.OwnerRequest;
import com.bluemoon.residence.dto.UpdateApartmentRequest;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.entity.ApartmentStatus;
import com.bluemoon.residence.entity.ApartmentType;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import com.bluemoon.residence.repository.HouseholdRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read and write operations for apartments ({@code /api/apartments}).
 */
@Service
public class ApartmentService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("code", "floor", "areaM2");
    private static final Set<String> IGNORE_CASE_SORT_FIELDS = Set.of("code");

    private final ApartmentRepository apartmentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final HouseholdRepository householdRepository;

    public ApartmentService(
            ApartmentRepository apartmentRepository,
            ApartmentOwnerRepository apartmentOwnerRepository,
            HouseholdRepository householdRepository
    ) {
        this.apartmentRepository = apartmentRepository;
        this.apartmentOwnerRepository = apartmentOwnerRepository;
        this.householdRepository = householdRepository;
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

    @Transactional
    public ApartmentDetailResponse create(CreateApartmentRequest request) {
        long primaryCount = request.owners().stream()
                .filter(owner -> Boolean.TRUE.equals(owner.isPrimary()))
                .count();
        if (primaryCount != 1) {
            throw new BusinessRuleException(
                    "INVALID_PRIMARY_OWNER",
                    "Căn hộ phải có đúng một người đại diện sở hữu"
            );
        }
        if (apartmentRepository.existsByCodeIgnoreCase(request.code())) {
            throw new ConflictException("Mã căn hộ đã tồn tại");
        }

        Apartment apartment = new Apartment();
        apartment.setCode(request.code());
        apartment.setFloor(request.floor());
        apartment.setAreaM2(request.areaM2());
        apartment.setType(request.type());
        apartment.setStatus(ApartmentStatus.VACANT);

        Apartment savedApartment;
        try {
            savedApartment = apartmentRepository.saveAndFlush(apartment);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Mã căn hộ đã tồn tại");
        }

        List<ApartmentOwner> owners = request.owners().stream()
                .map(ownerRequest -> toNewOwner(savedApartment, ownerRequest))
                .toList();
        List<ApartmentOwner> savedOwners = apartmentOwnerRepository.saveAllAndFlush(owners);
        return ApartmentDetailResponse.of(savedApartment, savedOwners);
    }

    @Transactional
    public ApartmentDetailResponse update(Long id, UpdateApartmentRequest request) {
        Apartment apartment = apartmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy căn hộ"));
        if (apartmentRepository.existsByCodeIgnoreCaseAndIdNot(request.code(), id)) {
            throw new ConflictException("Mã căn hộ đã tồn tại");
        }

        apartment.setCode(request.code());
        apartment.setFloor(request.floor());
        apartment.setAreaM2(request.areaM2());
        apartment.setType(request.type());

        Apartment savedApartment;
        try {
            savedApartment = apartmentRepository.saveAndFlush(apartment);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Mã căn hộ đã tồn tại");
        }

        List<ApartmentOwner> currentOwners = apartmentOwnerRepository.findByApartmentIdAndToDateIsNull(id);
        return ApartmentDetailResponse.of(savedApartment, currentOwners);
    }

    @Transactional
    public void delete(Long id) {
        Apartment apartment = apartmentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy căn hộ"));
        if (householdRepository.existsByApartmentId(id)
                || apartmentOwnerRepository.existsByApartmentIdAndToDateIsNotNull(id)) {
            throw new ConflictException("Căn hộ đã có dữ liệu liên quan, không thể xóa");
        }

        try {
            apartmentOwnerRepository.deleteByApartmentId(id);
            apartmentOwnerRepository.flush();
            apartmentRepository.delete(apartment);
            apartmentRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Căn hộ đã có dữ liệu liên quan, không thể xóa");
        } catch (ObjectOptimisticLockingFailureException ex) {
            throw new ConflictException("Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại");
        }
    }

    private ApartmentOwner toNewOwner(Apartment apartment, OwnerRequest request) {
        ApartmentOwner owner = new ApartmentOwner();
        owner.setApartment(apartment);
        owner.setFullName(request.fullName());
        owner.setIdNumber(request.idNumber());
        owner.setPhone(request.phone());
        owner.setPrimary(Boolean.TRUE.equals(request.isPrimary()));
        owner.setFromDate(request.fromDate());
        return owner;
    }

    private Pageable normalizePageable(Pageable pageable) {
        Sort clientSort = pageable.getSort();
        for (Sort.Order order : clientSort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
            }
            if (order.isIgnoreCase() && !IGNORE_CASE_SORT_FIELDS.contains(order.getProperty())) {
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
