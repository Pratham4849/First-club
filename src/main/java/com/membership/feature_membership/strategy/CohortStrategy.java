package com.membership.feature_membership.strategy;

import com.membership.common.constants.CircuitBreakerConstants;
import com.membership.common.constants.FeatureFlagConstants;
import com.membership.feature_membership.cohort.UserCohortEntryRepository;
import com.membership.feature_membership.entity.TierCriteria;
import com.membership.feature_membership.enums.CriteriaType;
import io.getunleash.Unleash;
import io.getunleash.UnleashContext;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Evaluates whether a user belongs to the required cohort for a tier criterion.
 * The cohort check is guarded by a per-cohort Unleash flag; defaults to false if the
 * circuit is open (fail-closed).
 */
@Slf4j
@Component
class CohortStrategy implements TierEvaluationStrategy {

    private final UserCohortEntryRepository cohortRepository;
    private final Unleash unleash;
    private final CircuitBreaker unleashCB;

    CohortStrategy(UserCohortEntryRepository cohortRepository,
                   Unleash unleash,
                   CircuitBreakerRegistry cbRegistry) {
        this.cohortRepository = cohortRepository;
        this.unleash = unleash;
        this.unleashCB = cbRegistry.circuitBreaker(CircuitBreakerConstants.UNLEASH);
    }

    @Override
    public CriteriaType criteriaType() {
        return CriteriaType.COHORT;
    }

    /**
     * Returns true when the cohort feature flag is enabled for this user and the user
     * is recorded in the required cohort.
     *
     * @param userId   user being evaluated
     * @param criteria criterion specifying the required cohort name via thresholdValue
     * @return true if the user qualifies under this cohort criterion
     */
    @Override
    public boolean evaluate(Long userId, TierCriteria criteria) {
        String requiredCohort = criteria.getThresholdValue();
        if (!isCohortRuleEnabled(userId, requiredCohort)) {
            return false;
        }
        return cohortRepository.findByKeyUserIdAndKeyCohort(userId, requiredCohort).isPresent();
    }

    private boolean isCohortRuleEnabled(Long userId, String cohort) {
        try {
            return CircuitBreaker.decorateSupplier(unleashCB, () -> {
                String flagName = FeatureFlagConstants.TIER_COHORT_FLAG_PREFIX + cohort.toLowerCase();
                UnleashContext ctx = UnleashContext.builder().userId(userId.toString()).build();
                return unleash.isEnabled(flagName, ctx, true);
            }).get();
        } catch (Exception e) {
            log.warn("Unleash circuit open — defaulting to false for cohort={}: {}", cohort, e.getMessage());
            return false;
        }
    }
}
