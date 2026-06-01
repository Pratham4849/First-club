package com.membership.feature_membership.service;

/** Scheduled renewal of memberships that are approaching their expiry date. */
public interface MembershipRenewalService {

    /** Finds and renews all auto-renew memberships expiring within the configured window. */
    void renewExpiringMemberships();
}
