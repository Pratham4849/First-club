package com.membership.common.constants;

/** Micrometer metric names used across the application. */
public final class MetricConstants {

    private MetricConstants() {}

    public static final String CACHE_HITS       = "membership.cache.hits";
    public static final String CACHE_MISSES     = "membership.cache.misses";
    public static final String TIER_EVALUATIONS = "membership.tier.evaluations";
    public static final String TIER_PROMOTIONS  = "membership.tier.promotions";
}
