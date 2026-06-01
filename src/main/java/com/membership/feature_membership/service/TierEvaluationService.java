package com.membership.feature_membership.service;

/** Handles tier eligibility checks for users based on their order history and cohort membership. */
public interface TierEvaluationService {

    /**
     * Evaluates the best matching tier for a user and applies it if it differs from the current one.
     *
     * @param userId user to evaluate
     */
    void evaluateUserTier(Long userId);

    /** Scheduled job that re-evaluates tier eligibility for all active members. */
    void evaluateAllActiveMembers();
}
