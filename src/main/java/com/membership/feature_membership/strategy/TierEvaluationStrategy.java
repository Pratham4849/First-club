package com.membership.feature_membership.strategy;

import com.membership.feature_membership.entity.TierCriteria;
import com.membership.feature_membership.enums.CriteriaType;

import java.time.LocalDateTime;

/** Contract for a single tier eligibility criterion, keyed by its CriteriaType. */
public interface TierEvaluationStrategy {

    /** Returns the criterion type this strategy handles. */
    CriteriaType criteriaType();

    /**
     * Checks whether a user satisfies the given criterion.
     *
     * @param userId   user being evaluated
     * @param criteria criterion with threshold and optional evaluation window
     * @return true if the user meets the criterion
     */
    boolean evaluate(Long userId, TierCriteria criteria);

    /**
     * Computes the start of the evaluation window. Returns LocalDateTime.MIN when
     * no period is defined, meaning all-time history is considered.
     *
     * @param periodDays optional rolling window in days; null means no restriction
     * @return window start date to use in repository queries
     */
    default LocalDateTime evaluationWindowStart(Integer periodDays) {
        return periodDays != null ? LocalDateTime.now().minusDays(periodDays) : LocalDateTime.MIN;
    }
}
