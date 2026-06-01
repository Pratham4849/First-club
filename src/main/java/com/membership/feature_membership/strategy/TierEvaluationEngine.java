package com.membership.feature_membership.strategy;

import com.membership.common.constants.CircuitBreakerConstants;
import com.membership.common.constants.FeatureFlagConstants;
import com.membership.feature_membership.entity.MembershipTier;
import com.membership.feature_membership.entity.TierCriteria;
import com.membership.feature_membership.enums.CriteriaType;
import io.getunleash.Unleash;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Routes tier evaluation to the appropriate strategy based on the criterion type.
 * The entire evaluation can be disabled via an Unleash flag; defaults to enabled if
 * the circuit is open (fail-open, so promotions aren't blocked by an Unleash outage).
 */
@Slf4j
@Component
public class TierEvaluationEngine {

    private final Map<CriteriaType, TierEvaluationStrategy> strategies;
    private final Unleash unleash;
    private final CircuitBreaker unleashCB;

    TierEvaluationEngine(List<TierEvaluationStrategy> strategyList,
                         Unleash unleash,
                         CircuitBreakerRegistry cbRegistry) {
        this.strategies = strategyList.stream()
            .collect(Collectors.toMap(TierEvaluationStrategy::criteriaType, Function.identity()));
        this.unleash = unleash;
        this.unleashCB = cbRegistry.circuitBreaker(CircuitBreakerConstants.UNLEASH);
    }

    /**
     * Checks if a user meets a tier's eligibility criteria. Respects the
     * tier.evaluation.enabled feature flag and the tier's requireAllCriteria setting.
     *
     * @param userId user to evaluate
     * @param tier   tier whose criteria should be checked
     * @return true if the user qualifies for the tier
     */
    public boolean userQualifiesForTier(Long userId, MembershipTier tier) {
        if (!isTierEvaluationEnabled()) {
            return false;
        }

        List<TierCriteria> criteria = tier.getCriteria();
        if (criteria.isEmpty()) return false;

        return tier.isRequireAllCriteria()
            ? criteria.stream().allMatch(c -> evaluate(userId, c))
            : criteria.stream().anyMatch(c -> evaluate(userId, c));
    }

    private boolean isTierEvaluationEnabled() {
        try {
            return CircuitBreaker.decorateSupplier(unleashCB,
                () -> unleash.isEnabled(FeatureFlagConstants.TIER_EVALUATION_ENABLED, true)
            ).get();
        } catch (Exception e) {
            log.warn("Unleash circuit open for tier.evaluation.enabled — defaulting to enabled: {}", e.getMessage());
            return true;
        }
    }

    private boolean evaluate(Long userId, TierCriteria criteria) {
        TierEvaluationStrategy strategy = strategies.get(criteria.getCriteriaType());
        return strategy != null && strategy.evaluate(userId, criteria);
    }
}
