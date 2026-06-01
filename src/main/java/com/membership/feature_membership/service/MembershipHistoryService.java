package com.membership.feature_membership.service;

import com.membership.feature_membership.dto.response.MembershipHistoryResponse;

import java.util.List;

/** Provides access to the immutable audit trail of membership state changes. */
public interface MembershipHistoryService {

    /**
     * Returns the full change history for a user's membership, ordered by event time.
     *
     * @param userId user whose history to retrieve
     * @return list of audit entries
     */
    List<MembershipHistoryResponse> getHistoryForUser(Long userId);
}
