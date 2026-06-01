package com.membership.common.constants;

/** Resilience4j circuit breaker instance names, matching application.properties keys. */
public final class CircuitBreakerConstants {

    private CircuitBreakerConstants() {}

    /** Circuit breaker for Cassandra cache calls — fail-open on trips. */
    public static final String CASSANDRA = "cassandra";

    /** Circuit breaker for Unleash feature flag calls — fail-closed for cohort, fail-open for eval. */
    public static final String UNLEASH   = "unleash";
}
