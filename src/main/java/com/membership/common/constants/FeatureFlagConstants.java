package com.membership.common.constants;

/** Unleash feature flag names used across the application. */
public final class FeatureFlagConstants {

    private FeatureFlagConstants() {}

    /** Master switch for individual per-user tier evaluation triggered by order events. */
    public static final String TIER_EVALUATION_ENABLED      = "tier.evaluation.enabled";

    /** Kill switch for the scheduled bulk tier evaluation job. */
    public static final String TIER_BULK_EVALUATION_ENABLED = "tier.bulk-evaluation.enabled";

    /** Prefix for per-cohort evaluation flags; cohort name is appended lowercase. */
    public static final String TIER_COHORT_FLAG_PREFIX      = "tier.cohort.";
}
