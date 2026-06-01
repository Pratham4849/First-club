package com.membership.common.constants;

/** ShedLock distributed-lock names used on scheduled jobs. */
public final class ShedLockConstants {

    private ShedLockConstants() {}

    public static final String OUTBOX_PUBLISHER     = "outboxPublisher";
    public static final String MEMBERSHIP_RENEWAL   = "membershipRenewal";
    public static final String TIER_BULK_EVALUATION = "tierBulkEvaluation";
}
