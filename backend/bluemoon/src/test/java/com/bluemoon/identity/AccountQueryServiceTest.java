package com.bluemoon.identity;

import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.identity.entity.AccountStatus;
import com.bluemoon.identity.entity.UserAccount;
import com.bluemoon.identity.repository.UserAccountRepository;
import com.bluemoon.identity.service.AccountQueryServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountQueryServiceTest {

    private final UserAccountRepository userAccountRepository = mock(UserAccountRepository.class);
    private final AccountQueryServiceImpl service = new AccountQueryServiceImpl(userAccountRepository);

    @Test
    void emptyOrNullInputReturnsEmptyMapWithoutQuery() {
        assertTrue(service.getAccountSummaries(List.of()).isEmpty());
        assertTrue(service.getAccountSummaries(null).isEmpty());
        assertTrue(service.getAccountSummaries(Arrays.asList(null, null)).isEmpty());
        verify(userAccountRepository, never()).findAllById(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void looksUpDistinctIdsInOneQueryAndKeysResultById() {
        when(userAccountRepository.findAllById(any())).thenReturn(List.of(
                account(1L, "Nguyễn Văn A", AccountStatus.ACTIVE),
                account(2L, "Trần Thị B", AccountStatus.LOCKED)
        ));

        Map<Long, AccountSummaryDTO> result = service.getAccountSummaries(Arrays.asList(1L, 2L, 1L, null, 99L));

        ArgumentCaptor<Collection<Long>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(userAccountRepository).findAllById(ids.capture());
        assertEquals(Set.of(1L, 2L, 99L), Set.copyOf(ids.getValue()));
        assertEquals(Map.of(
                1L, new AccountSummaryDTO(1L, "Nguyễn Văn A"),
                2L, new AccountSummaryDTO(2L, "Trần Thị B")
        ), result);
    }

    private UserAccount account(Long id, String fullName, AccountStatus status) {
        UserAccount account = new UserAccount();
        account.setId(id);
        account.setFullName(fullName);
        account.setStatus(status);
        return account;
    }
}
