package com.bluemoon.identity.service;

import com.bluemoon.identity.api.AccountQueryService;
import com.bluemoon.identity.api.AccountSummaryDTO;
import com.bluemoon.identity.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Implements {@link AccountQueryService}, the identity module's read contract for other modules.
 */
@Service
public class AccountQueryServiceImpl implements AccountQueryService {

    private final UserAccountRepository userAccountRepository;

    public AccountQueryServiceImpl(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, AccountSummaryDTO> getAccountSummaries(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        Set<Long> distinctIds = ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (distinctIds.isEmpty()) {
            return Map.of();
        }
        return userAccountRepository.findAllById(distinctIds).stream()
                .map(account -> new AccountSummaryDTO(account.getId(), account.getFullName()))
                .collect(Collectors.toUnmodifiableMap(AccountSummaryDTO::id, Function.identity()));
    }
}
