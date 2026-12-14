package com.bluemoon.identity.service;

import com.bluemoon.common.exception.ApiException;
import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.security.SecurityUtils;
import com.bluemoon.common.web.PageResponse;
import com.bluemoon.identity.dto.AdminUserResponse;
import com.bluemoon.identity.dto.ChangeRoleRequest;
import com.bluemoon.identity.dto.ChangeStatusRequest;
import com.bluemoon.identity.dto.CreateUserRequest;
import com.bluemoon.identity.dto.CreatedUserResponse;
import com.bluemoon.identity.dto.ProfileUpdateRequest;
import com.bluemoon.identity.dto.ResetPasswordRequest;
import com.bluemoon.identity.dto.TemporaryPasswordResponse;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Admin operations on board member accounts under {@code /api/admin/users}.
 */
@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private static final String SELF_MODIFICATION_CODE = "SELF_MODIFICATION_NOT_ALLOWED";
    private static final String SELF_MODIFICATION_MESSAGE =
            "Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình";
    private static final String LAST_ADMIN_CODE = "LAST_ADMIN";
    private static final String LAST_ADMIN_MESSAGE =
            "Hệ thống phải còn ít nhất một quản trị viên đang hoạt động";

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "username",
            "fullName",
            "role",
            "status",
            "createdAt",
            "lastLoginAt"
    );

    private final UserAccountRepository userAccountRepository;
    private final AccountProfileWriter accountProfileWriter;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public AdminUserService(
            UserAccountRepository userAccountRepository,
            AccountProfileWriter accountProfileWriter,
            TemporaryPasswordGenerator temporaryPasswordGenerator,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.userAccountRepository = userAccountRepository;
        this.accountProfileWriter = accountProfileWriter;
        this.temporaryPasswordGenerator = temporaryPasswordGenerator;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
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

    @Transactional
    public CreatedUserResponse create(CreateUserRequest request) {
        Long actorId = SecurityUtils.currentUserId();
        if (userAccountRepository.existsByUsernameIgnoreCase(request.username())) {
            throw new ConflictException("Tên đăng nhập đã tồn tại");
        }

        UserAccount account = new UserAccount();
        UserAccount saved;
        String generated;
        try {
            accountProfileWriter.applyProfile(account, request.fullName(), request.email(), request.phone());

            Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
            LocalDateTime createdAt = LocalDateTime.ofInstant(now, clock.getZone());
            generated = request.temporaryPassword() == null
                    ? temporaryPasswordGenerator.generate()
                    : null;
            String rawPassword = generated != null ? generated : request.temporaryPassword();

            account.setUsername(request.username());
            account.setRole(request.role());
            account.setStatus(AccountStatus.ACTIVE);
            account.setMustChangePassword(true);
            account.setCreatedBy(actorId);
            account.setCreatedAt(createdAt);
            account.changePassword(passwordEncoder.encode(rawPassword), createdAt);

            saved = userAccountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Tên đăng nhập hoặc email đã tồn tại");
        }

        String passwordSource = generated != null ? "GENERATED" : "ENTERED";
        log.info(
                "ACCOUNT_CREATED actorId={} targetId={} targetUsername={} role={} passwordSource={}",
                actorId,
                saved.getId(),
                saved.getUsername(),
                saved.getRole(),
                passwordSource
        );
        return CreatedUserResponse.from(saved, generated);
    }

    @Transactional
    public AdminUserResponse updateProfile(Long id, ProfileUpdateRequest request) {
        Long actorId = SecurityUtils.currentUserId();
        UserAccount account = findAccount(id);

        UserAccount saved;
        try {
            accountProfileWriter.applyProfile(account, request.fullName(), request.email(), request.phone());
            saved = userAccountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email đã được dùng cho tài khoản khác");
        }

        log.info(
                "ACCOUNT_PROFILE_UPDATED actorId={} targetId={} targetUsername={}",
                actorId,
                saved.getId(),
                saved.getUsername()
        );
        return AdminUserResponse.from(saved);
    }

    @Transactional
    public AdminUserResponse changeRole(Long id, ChangeRoleRequest request) {
        List<UserAccount> activeAdmins = userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE);
        UserAccount account = userAccountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));

        Role currentRole = account.getRole();
        Role newRole = request.role();
        if (currentRole == newRole) {
            return AdminUserResponse.from(account);
        }

        Long actorId = SecurityUtils.currentUserId();
        if (Objects.equals(id, actorId)) {
            throw new BusinessRuleException(SELF_MODIFICATION_CODE, SELF_MODIFICATION_MESSAGE);
        }

        if (currentRole == Role.ADMIN
                && account.getStatus() == AccountStatus.ACTIVE
                && newRole != Role.ADMIN
                && activeAdmins.size() <= 1) {
            throw new BusinessRuleException(LAST_ADMIN_CODE, LAST_ADMIN_MESSAGE);
        }

        account.setRole(newRole);
        userAccountRepository.save(account);
        log.info(
                "ACCOUNT_ROLE_CHANGED actorId={} targetId={} targetUsername={} from={} to={}",
                actorId,
                account.getId(),
                account.getUsername(),
                currentRole,
                newRole
        );
        return AdminUserResponse.from(account);
    }

    @Transactional
    public AdminUserResponse changeStatus(Long id, ChangeStatusRequest request) {
        List<UserAccount> activeAdmins = userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE);
        UserAccount account = userAccountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));

        AccountStatus currentStatus = account.getStatus();
        AccountStatus newStatus = request.status();
        if (currentStatus == newStatus) {
            return AdminUserResponse.from(account);
        }

        Long actorId = SecurityUtils.currentUserId();
        if (Objects.equals(id, actorId)) {
            throw new BusinessRuleException(SELF_MODIFICATION_CODE, SELF_MODIFICATION_MESSAGE);
        }

        if (account.getRole() == Role.ADMIN
                && currentStatus == AccountStatus.ACTIVE
                && newStatus != AccountStatus.ACTIVE
                && activeAdmins.size() <= 1) {
            throw new BusinessRuleException(LAST_ADMIN_CODE, LAST_ADMIN_MESSAGE);
        }

        account.setStatus(newStatus);
        userAccountRepository.save(account);
        log.info(
                "ACCOUNT_STATUS_CHANGED actorId={} targetId={} targetUsername={} from={} to={}",
                actorId,
                account.getId(),
                account.getUsername(),
                currentStatus,
                newStatus
        );
        return AdminUserResponse.from(account);
    }

    @Transactional
    public TemporaryPasswordResponse resetPassword(Long id, ResetPasswordRequest request) {
        UserAccount account = findAccount(id);

        Long actorId = SecurityUtils.currentUserId();
        if (Objects.equals(id, actorId)) {
            throw new BusinessRuleException(SELF_MODIFICATION_CODE, SELF_MODIFICATION_MESSAGE);
        }

        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        LocalDateTime changedAt = LocalDateTime.ofInstant(now, clock.getZone());
        String typed = request == null ? null : request.temporaryPassword();
        String generated = typed == null ? temporaryPasswordGenerator.generate() : null;
        String rawPassword = generated != null ? generated : typed;

        account.changePassword(passwordEncoder.encode(rawPassword), changedAt);
        account.setMustChangePassword(true);
        userAccountRepository.save(account);

        String passwordSource = generated != null ? "GENERATED" : "ENTERED";
        log.info(
                "ACCOUNT_PASSWORD_RESET actorId={} targetId={} targetUsername={} passwordSource={}",
                actorId,
                account.getId(),
                account.getUsername(),
                passwordSource
        );
        return new TemporaryPasswordResponse(generated);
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
