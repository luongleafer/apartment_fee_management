package com.bluemoon.identity.service;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.common.exception.NotFoundException;
import com.bluemoon.common.validation.ValidPasswordValidator;
import com.bluemoon.identity.dto.ChangePasswordRequest;
import com.bluemoon.identity.dto.LoginResponse;
import com.bluemoon.identity.dto.MeResponse;
import com.bluemoon.identity.dto.ProfileUpdateRequest;
import com.bluemoon.identity.dto.UserSummary;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.security.IssuedToken;
import com.bluemoon.identity.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * The current account's own profile and password ({@code /api/me}).
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final UserAccountRepository userAccountRepository;
    private final AccountProfileWriter accountProfileWriter;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    public AccountService(
            UserAccountRepository userAccountRepository,
            AccountProfileWriter accountProfileWriter,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            Clock clock
    ) {
        this.userAccountRepository = userAccountRepository;
        this.accountProfileWriter = accountProfileWriter;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MeResponse getMe(Long userId) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));
        return MeResponse.from(account);
    }

    @Transactional
    public MeResponse updateOwnProfile(Long userId, ProfileUpdateRequest request) {
        UserAccount account = userAccountRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản"));

        UserAccount saved;
        try {
            accountProfileWriter.applyProfile(account, request.fullName(), request.email(), request.phone());
            saved = userAccountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email đã được dùng cho tài khoản khác");
        }

        log.info(
                "ACCOUNT_PROFILE_UPDATED actorId={} targetId={} targetUsername={}",
                userId,
                saved.getId(),
                saved.getUsername()
        );
        return MeResponse.from(saved);
    }

    @Transactional
    public LoginResponse changeOwnPassword(Long userId, ChangePasswordRequest request) {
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

        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        LocalDateTime changedAt = LocalDateTime.ofInstant(now, clock.getZone());
        account.changePassword(passwordEncoder.encode(request.newPassword()), changedAt);
        account.setMustChangePassword(false);
        userAccountRepository.save(account);

        IssuedToken issued = jwtService.issue(account, now);
        return new LoginResponse(issued.token(), issued.expiresAt(), UserSummary.from(account));
    }
}
