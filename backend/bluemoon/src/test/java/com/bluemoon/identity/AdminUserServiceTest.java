package com.bluemoon.identity;

import com.bluemoon.common.exception.BusinessRuleException;
import com.bluemoon.common.security.CurrentUser;
import com.bluemoon.identity.dto.AdminUserResponse;
import com.bluemoon.identity.dto.ChangeRoleRequest;
import com.bluemoon.identity.dto.ChangeStatusRequest;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.Role;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.service.AccountProfileWriter;
import com.bluemoon.identity.service.AdminUserService;
import com.bluemoon.identity.service.TemporaryPasswordGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserServiceTest {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-13T04:00:00Z"),
            VIETNAM_ZONE
    );

    private UserAccountRepository userAccountRepository;
    private AdminUserService adminUserService;

    @BeforeEach
    void setUp() {
        userAccountRepository = mock(UserAccountRepository.class);
        adminUserService = new AdminUserService(
                userAccountRepository,
                mock(AccountProfileWriter.class),
                mock(TemporaryPasswordGenerator.class),
                mock(PasswordEncoder.class),
                FIXED_CLOCK
        );

        CurrentUser actor = new CurrentUser(1L, "admin1", "ADMIN", false);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                actor,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void lastAdminCannotBeDemoted() {
        UserAccount target = account(2L, "admin2", Role.ADMIN, AccountStatus.ACTIVE);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(target));
        when(userAccountRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(target));

        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> adminUserService.changeRole(2L, new ChangeRoleRequest(Role.STAFF))
        );

        assertEquals("LAST_ADMIN", ex.getCode());
        assertEquals("Hệ thống phải còn ít nhất một quản trị viên đang hoạt động", ex.getMessage());
        assertEquals(Role.ADMIN, target.getRole());
        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void lastAdminCannotBeLocked() {
        UserAccount target = account(2L, "admin2", Role.ADMIN, AccountStatus.ACTIVE);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(target));
        when(userAccountRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(target));

        BusinessRuleException ex = assertThrows(
                BusinessRuleException.class,
                () -> adminUserService.changeStatus(2L, new ChangeStatusRequest(AccountStatus.LOCKED))
        );

        assertEquals("LAST_ADMIN", ex.getCode());
        assertEquals("Hệ thống phải còn ít nhất một quản trị viên đang hoạt động", ex.getMessage());
        assertEquals(AccountStatus.ACTIVE, target.getStatus());
        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void demotingNonLastAdminSucceeds() {
        UserAccount admin1 = account(1L, "admin1", Role.ADMIN, AccountStatus.ACTIVE);
        UserAccount admin2 = account(2L, "admin2", Role.ADMIN, AccountStatus.ACTIVE);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(admin1, admin2));
        when(userAccountRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(admin2));

        AdminUserResponse response = adminUserService.changeRole(2L, new ChangeRoleRequest(Role.STAFF));

        assertEquals(Role.STAFF, admin2.getRole());
        assertEquals(Role.STAFF, response.role());
        verify(userAccountRepository).save(admin2);
    }

    @Test
    void lockingNonLastAdminSucceeds() {
        UserAccount admin1 = account(1L, "admin1", Role.ADMIN, AccountStatus.ACTIVE);
        UserAccount admin2 = account(2L, "admin2", Role.ADMIN, AccountStatus.ACTIVE);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(admin1, admin2));
        when(userAccountRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(admin2));

        AdminUserResponse response = adminUserService.changeStatus(2L, new ChangeStatusRequest(AccountStatus.LOCKED));

        assertEquals(AccountStatus.LOCKED, admin2.getStatus());
        assertEquals(AccountStatus.LOCKED, response.status());
        verify(userAccountRepository).save(admin2);
    }

    @Test
    void demotingLockedAdminAllowedEvenWhenOnlyOneActiveAdminRemains() {
        UserAccount admin1 = account(1L, "admin1", Role.ADMIN, AccountStatus.ACTIVE);
        UserAccount lockedAdmin = account(2L, "admin2", Role.ADMIN, AccountStatus.LOCKED);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(admin1));
        when(userAccountRepository.findByIdForUpdate(2L))
                .thenReturn(Optional.of(lockedAdmin));

        AdminUserResponse response = adminUserService.changeRole(2L, new ChangeRoleRequest(Role.STAFF));

        assertEquals(Role.STAFF, lockedAdmin.getRole());
        assertEquals(Role.STAFF, response.role());
    }

    @Test
    void selfModificationCheckedBeforeLastAdmin() {
        UserAccount self = account(1L, "admin1", Role.ADMIN, AccountStatus.ACTIVE);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(self));
        when(userAccountRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(self));

        BusinessRuleException roleEx = assertThrows(
                BusinessRuleException.class,
                () -> adminUserService.changeRole(1L, new ChangeRoleRequest(Role.STAFF))
        );
        assertEquals("SELF_MODIFICATION_NOT_ALLOWED", roleEx.getCode());
        assertEquals(
                "Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình",
                roleEx.getMessage()
        );
        assertEquals(Role.ADMIN, self.getRole());

        BusinessRuleException statusEx = assertThrows(
                BusinessRuleException.class,
                () -> adminUserService.changeStatus(1L, new ChangeStatusRequest(AccountStatus.LOCKED))
        );
        assertEquals("SELF_MODIFICATION_NOT_ALLOWED", statusEx.getCode());
        assertEquals(
                "Không thể tự khóa, tự đổi quyền hoặc tự đặt lại mật khẩu của chính mình",
                statusEx.getMessage()
        );
        assertEquals(AccountStatus.ACTIVE, self.getStatus());
        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void sameValueCheckedBeforeSelfModificationAndLastAdmin() {
        UserAccount self = account(1L, "admin1", Role.ADMIN, AccountStatus.ACTIVE);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(self));
        when(userAccountRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(self));

        AdminUserResponse roleResponse = adminUserService.changeRole(1L, new ChangeRoleRequest(Role.ADMIN));
        AdminUserResponse statusResponse = adminUserService.changeStatus(1L, new ChangeStatusRequest(AccountStatus.ACTIVE));

        assertEquals(Role.ADMIN, roleResponse.role());
        assertEquals(AccountStatus.ACTIVE, statusResponse.status());
        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void locksAdminsBeforeTarget() {
        UserAccount admin1 = account(1L, "admin1", Role.ADMIN, AccountStatus.ACTIVE);
        UserAccount staff = account(5L, "canbo01", Role.STAFF, AccountStatus.ACTIVE);
        when(userAccountRepository.lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(admin1));
        when(userAccountRepository.findByIdForUpdate(5L))
                .thenReturn(Optional.of(staff));

        adminUserService.changeRole(5L, new ChangeRoleRequest(Role.ACCOUNTANT));
        adminUserService.changeStatus(5L, new ChangeStatusRequest(AccountStatus.LOCKED));

        InOrder order = inOrder(userAccountRepository);
        order.verify(userAccountRepository).lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE);
        order.verify(userAccountRepository).findByIdForUpdate(5L);
        order.verify(userAccountRepository).lockByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE);
        order.verify(userAccountRepository).findByIdForUpdate(5L);
        verify(userAccountRepository, never()).findById(any());
    }

    private UserAccount account(Long id, String username, Role role, AccountStatus status) {
        UserAccount account = new UserAccount();
        account.setId(id);
        account.setUsername(username);
        account.setFullName("User " + username);
        account.setRole(role);
        account.setStatus(status);
        account.setCreatedAt(LocalDateTime.of(2026, 12, 13, 11, 0, 0));
        return account;
    }
}
