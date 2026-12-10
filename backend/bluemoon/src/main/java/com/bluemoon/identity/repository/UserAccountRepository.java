package com.bluemoon.identity.repository;

import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data repository for {@link UserAccount}. Only the identity module may use it.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    boolean existsByRole(Role role);
}
