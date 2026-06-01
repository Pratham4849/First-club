package com.membership.common.constants;

/** Spring Cache names backed by Caffeine. TTL and size are set in CacheConfig. */
public final class CacheConstants {

    private CacheConstants() {}

    /** Tier list with criteria eagerly loaded — used by tier evaluation engine. */
    public static final String TIER_CRITERIA      = "tierCriteria";

    /** Available membership plans for catalog display. */
    public static final String MEMBERSHIP_PLANS   = "membershipPlans";

    /** Available membership tiers with benefits for catalog display. */
    public static final String MEMBERSHIP_TIERS   = "membershipTiers";
}
