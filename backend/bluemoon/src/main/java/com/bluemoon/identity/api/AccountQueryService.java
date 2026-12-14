package com.bluemoon.identity.api;

import java.util.Collection;
import java.util.Map;

/**
 * Public contract of the identity module for other modules (02-architecture.md, "Điểm nối giữa identity và billing").
 * <p>First consumer: billing, to show who collected a payment ({@code payment.collected_by}). Other modules store
 * only the account's {@code Long} id (from {@code SecurityUtils.currentUserId()}) and resolve names through this
 * interface, never through identity entities or repositories.
 */
public interface AccountQueryService {

    /**
     * Looks up accounts by id in one query, so a list screen does not issue one query per row.
     * Locked accounts are included: a payment collected by an account that was later locked still shows its name.
     *
     * @param ids account ids; {@code null} elements are ignored, duplicates are allowed
     * @return summaries keyed by id; ids with no account are absent from the map; empty input gives an empty map
     */
    Map<Long, AccountSummaryDTO> getAccountSummaries(Collection<Long> ids);
}
