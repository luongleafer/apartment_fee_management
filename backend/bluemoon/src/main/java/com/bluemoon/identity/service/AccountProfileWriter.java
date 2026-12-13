package com.bluemoon.identity.service;

import com.bluemoon.common.exception.ConflictException;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import org.springframework.stereotype.Component;

/**
 * Shared profile writer for account provisioning and profile updates. Expects already-normalized inputs
 * and checks email uniqueness <em>before</em> mutating {@code target} so Hibernate's auto-flush never
 * triggers a raw database {@code UNIQUE} violation ahead of the check.
 */
@Component
public class AccountProfileWriter {

    private final UserAccountRepository userAccountRepository;

    public AccountProfileWriter(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    public void applyProfile(UserAccount target, String fullName, String email, String phone) {
        if (email != null) {
            boolean emailTaken = target.getId() == null
                    ? userAccountRepository.existsByEmailIgnoreCase(email)
                    : userAccountRepository.existsByEmailIgnoreCaseAndIdNot(email, target.getId());
            if (emailTaken) {
                throw new ConflictException("Email đã được dùng cho tài khoản khác");
            }
        }
        target.setFullName(fullName);
        target.setEmail(email);
        target.setPhone(phone);
    }
}
