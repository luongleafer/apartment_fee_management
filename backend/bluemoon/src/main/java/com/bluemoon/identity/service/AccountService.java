package com.bluemoon.identity.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.validation.ValidPasswordValidator;
import com.bluemoon.identity.dto.ChangePasswordRequest;
import com.bluemoon.identity.dto.MeResponse;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The current account's own profile and password. Admin management of other accounts
 * ({@code /api/admin/users}) is not implemented yet.
 */
@Service
public class AccountService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public MeResponse getMe(Long userId) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));
        return new MeResponse(
                account.getId(),
                account.getUsername(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getRole(),
                account.isMustChangePassword(),
                account.getLastLoginAt()
        );
    }

    @Transactional
    public void changeOwnPassword(Long userId, ChangePasswordRequest request) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));

        if (ValidPasswordValidator.exceedsMaxBytes(request.currentPassword())
                || !passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new BusinessRuleException("WRONG_CURRENT_PASSWORD", "Mật khẩu hiện tại không đúng");
        }
        // currentPassword was just verified against the stored hash, so plain equality tells whether the
        // "new" password is the same one. Without this, a forced change (mustChangePassword) could be
        // skipped by re-submitting the initial password.
        if (request.newPassword().equals(request.currentPassword())) {
            throw new BusinessRuleException("PASSWORD_UNCHANGED", "Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.setMustChangePassword(false);
        userAccountRepository.save(account);
    }
}
