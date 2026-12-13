package com.bluemoon.identity.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.identity.dto.AdminUserResponse;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;

/**
 * Admin operations on board member accounts under {@code /api/admin/users}.
 */
@Service
public class AdminUserService {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "username",
            "fullName",
            "role",
            "status",
            "createdAt",
            "lastLoginAt"
    );

    private final UserAccountRepository userAccountRepository;

    public AdminUserService(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(
            String keyword,
            Role role,
            AccountStatus status,
            Pageable pageable
    ) {
        for (Sort.Order order : pageable.getSort()) {
            if (!ALLOWED_SORT_PROPERTIES.contains(order.getProperty())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Trường sắp xếp không hợp lệ");
            }
        }

        Sort baseSort = pageable.getSort().isSorted()
                ? pageable.getSort()
                : Sort.by(Sort.Direction.DESC, "createdAt");
        Sort stableSort = baseSort.and(Sort.by(Sort.Direction.DESC, "id"));
        Pageable effectivePageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), stableSort);

        String keywordPattern = toLikePattern(keyword);
        Page<UserAccount> page = userAccountRepository.search(keywordPattern, role, status, effectivePageable);
        return PageResponse.of(page, AdminUserResponse::from);
    }

    @Transactional(readOnly = true)
    public AdminUserResponse get(Long id) {
        return AdminUserResponse.from(findAccount(id));
    }

    UserAccount findAccount(Long id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));
    }

    private String toLikePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.trim()
                .toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
