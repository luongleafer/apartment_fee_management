package com.bluemoon.residence.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.residence.dto.OwnerRequest;
import com.bluemoon.residence.dto.OwnerResponse;
import com.bluemoon.residence.dto.UpdateOwnerRequest;
import com.bluemoon.residence.entity.Apartment;
import com.bluemoon.residence.entity.ApartmentOwner;
import com.bluemoon.residence.repository.ApartmentOwnerRepository;
import com.bluemoon.residence.repository.ApartmentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read and write operations for apartment owners (ADR 0008).
 */
@Service
public class ApartmentOwnerService {

    private static final String CONCURRENT_MODIFICATION_MESSAGE =
            "Dữ liệu vừa được thay đổi, vui lòng tải lại và thử lại";

    private final ApartmentRepository apartmentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;

    public ApartmentOwnerService(
            ApartmentRepository apartmentRepository,
            ApartmentOwnerRepository apartmentOwnerRepository
    ) {
        this.apartmentRepository = apartmentRepository;
        this.apartmentOwnerRepository = apartmentOwnerRepository;
    }

    @Transactional(readOnly = true)
    public List<OwnerResponse> list(Long apartmentId, boolean currentOnly) {
        if (!apartmentRepository.existsById(apartmentId)) {
            throw new NotFoundException("Không tìm thấy căn hộ");
        }
        List<ApartmentOwner> owners = currentOnly
                ? apartmentOwnerRepository.findByApartmentIdAndToDateIsNullOrderByFromDateDescIdDesc(apartmentId)
                : apartmentOwnerRepository.findByApartmentIdOrderByFromDateDescIdDesc(apartmentId);
        return owners.stream()
                .map(OwnerResponse::from)
                .toList();
    }

    @Transactional
    public OwnerResponse add(Long apartmentId, OwnerRequest request) {
        Apartment apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy căn hộ"));

        boolean wantPrimary = Boolean.TRUE.equals(request.isPrimary());
        ApartmentOwner newOwner = new ApartmentOwner();
        newOwner.setApartment(apartment);
        newOwner.setFullName(request.fullName());
        newOwner.setIdNumber(request.idNumber());
        newOwner.setPhone(request.phone());
        newOwner.setPrimary(wantPrimary);
        newOwner.setFromDate(request.fromDate());

        try {
            if (wantPrimary) {
                demoteCurrentPrimary(apartmentId);
            }
            ApartmentOwner saved = apartmentOwnerRepository.save(newOwner);
            apartmentOwnerRepository.flush();
            return OwnerResponse.from(saved);
        } catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException ex) {
            throw new ConflictException(CONCURRENT_MODIFICATION_MESSAGE);
        }
    }

    @Transactional
    public OwnerResponse update(Long ownerId, UpdateOwnerRequest request) {
        ApartmentOwner owner = apartmentOwnerRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy chủ sở hữu"));

        if (owner.getToDate() != null) {
            throw new BusinessRuleException(
                    "OWNER_ENDED",
                    "Chủ sở hữu này đã kết thúc sở hữu, không thể sửa"
            );
        }
        if (request.toDate() != null && request.toDate().isBefore(request.fromDate())) {
            throw new BusinessRuleException(
                    "INVALID_DATE_RANGE",
                    "Ngày kết thúc sở hữu phải sau hoặc bằng ngày bắt đầu"
            );
        }

        boolean wantPrimary = Boolean.TRUE.equals(request.isPrimary());
        if (request.toDate() != null && (owner.isPrimary() || wantPrimary)) {
            throw new BusinessRuleException(
                    "INVALID_PRIMARY_OWNER",
                    "Hãy chọn người đại diện khác trước khi kết thúc sở hữu của người đại diện"
            );
        }
        if (owner.isPrimary() && !wantPrimary) {
            throw new BusinessRuleException(
                    "INVALID_PRIMARY_OWNER",
                    "Căn hộ phải có đúng một người đại diện sở hữu"
            );
        }

        boolean promoteToPrimary = !owner.isPrimary() && wantPrimary;
        try {
            if (promoteToPrimary) {
                demoteCurrentPrimary(owner.getApartment().getId());
            }
            owner.setFullName(request.fullName());
            owner.setIdNumber(request.idNumber());
            owner.setPhone(request.phone());
            owner.setPrimary(wantPrimary);
            owner.setFromDate(request.fromDate());
            owner.setToDate(request.toDate());
            ApartmentOwner saved = apartmentOwnerRepository.save(owner);
            apartmentOwnerRepository.flush();
            return OwnerResponse.from(saved);
        } catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException ex) {
            throw new ConflictException(CONCURRENT_MODIFICATION_MESSAGE);
        }
    }

    private void demoteCurrentPrimary(Long apartmentId) {
        apartmentOwnerRepository.findCurrentPrimaryOwnerByApartmentId(apartmentId)
                .ifPresent(currentPrimary -> {
                    currentPrimary.setPrimary(false);
                    apartmentOwnerRepository.save(currentPrimary);
                    apartmentOwnerRepository.flush();
                });
    }
}
