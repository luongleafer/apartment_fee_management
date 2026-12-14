package com.bluemoon.fee.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.fee.api.CalcMethod;
import com.bluemoon.fee.dto.CreateFeeTypeRequest;
import com.bluemoon.fee.dto.FeeTypeResponse;
import com.bluemoon.fee.dto.UpdateFeeTypeRequest;
import com.bluemoon.fee.entity.FeeType;
import com.bluemoon.fee.repository.FeeTypeRepository;
import com.bluemoon.fee.repository.PeriodFeeRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manages the catalog of configurable {@link FeeType} definitions.
 * Changing a fee type's unit price only affects periods created or configured afterward;
 * its calculation method cannot be changed once assigned to any collection period;
 * fee types are deactivated rather than deleted.
 */
@Service
public class FeeTypeService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id", "name", "unitPrice", "calcMethod", "active"
    );

    private final FeeTypeRepository feeTypeRepository;
    private final PeriodFeeRepository periodFeeRepository;

    public FeeTypeService(FeeTypeRepository feeTypeRepository, PeriodFeeRepository periodFeeRepository) {
        this.feeTypeRepository = feeTypeRepository;
        this.periodFeeRepository = periodFeeRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<FeeTypeResponse> list(
            Boolean active,
            CalcMethod calcMethod,
            String name,
            Pageable pageable
    ) {
        validateSort(pageable.getSort());
        Specification<FeeType> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (calcMethod != null) {
                predicates.add(cb.equal(root.get("calcMethod"), calcMethod));
            }
            if (name != null && !name.isBlank()) {
                String pattern = "%" + escapeLike(name.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.like(cb.lower(root.get("name")), pattern, '\\'));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<FeeType> page = feeTypeRepository.findAll(spec, pageable);
        return PageResponse.of(page, FeeTypeService::toResponse);
    }

    @Transactional(readOnly = true)
    public FeeTypeResponse getById(Long id) {
        FeeType feeType = feeTypeRepository.findById(id)
                .orElseThrow(() -> feeTypeNotFound(id));
        return toResponse(feeType);
    }

    @Transactional
    public FeeTypeResponse create(CreateFeeTypeRequest request) {
        String normalizedName = request.name().trim();
        if (feeTypeRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ConflictException("FEE_TYPE_EXISTS", "Tên loại phí đã tồn tại");
        }

        FeeType feeType = new FeeType();
        feeType.setName(normalizedName);
        feeType.setUnitPrice(request.unitPrice());
        feeType.setCalcMethod(request.calcMethod());
        feeType.setActive(true);
        return toResponse(feeTypeRepository.save(feeType));
    }

    @Transactional
    public FeeTypeResponse update(Long id, UpdateFeeTypeRequest request) {
        FeeType feeType = feeTypeRepository.findById(id)
                .orElseThrow(() -> feeTypeNotFound(id));

        String normalizedName = null;
        if (request.name() != null) {
            normalizedName = request.name().trim();
            if (feeTypeRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
                throw new ConflictException("FEE_TYPE_EXISTS", "Tên loại phí đã tồn tại");
            }
        }

        if (request.calcMethod() != null
                && request.calcMethod() != feeType.getCalcMethod()
                && periodFeeRepository.existsByIdFeeTypeId(id)) {
            throw new BusinessRuleException(
                    "USED_FEE_TYPE",
                    "Không thể thay đổi cách tính phí cho loại phí đã được sử dụng"
            );
        }

        if (normalizedName != null) {
            feeType.setName(normalizedName);
        }
        if (request.unitPrice() != null) {
            feeType.setUnitPrice(request.unitPrice());
        }
        if (request.calcMethod() != null) {
            feeType.setCalcMethod(request.calcMethod());
        }
        if (request.active() != null) {
            feeType.setActive(request.active());
        }
        return toResponse(feeTypeRepository.save(feeType));
    }

    private static FeeTypeResponse toResponse(FeeType feeType) {
        return new FeeTypeResponse(
                feeType.getId(),
                feeType.getName(),
                feeType.getUnitPrice(),
                feeType.getCalcMethod(),
                feeType.isActive()
        );
    }

    private static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "VALIDATION_ERROR",
                        "Trường sắp xếp không hợp lệ: " + order.getProperty()
                );
            }
        }
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    static NotFoundException feeTypeNotFound(Long id) {
        return new NotFoundException("Không tìm thấy loại phí với mã " + id.toString());
    }
}
