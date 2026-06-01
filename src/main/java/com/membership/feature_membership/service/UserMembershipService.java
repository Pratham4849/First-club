package com.membership.feature_membership.service;

import com.membership.feature_membership.dto.request.ChangeBillingPlanRequest;
import com.membership.feature_membership.dto.request.ChangeTierRequest;
import com.membership.feature_membership.dto.request.SubscribeRequest;
import com.membership.feature_membership.dto.response.UserMembershipResponse;

/** Manages membership lifecycle operations for individual users. */
public interface UserMembershipService {

    /**
     * Creates a new active membership for a user. Throws if one already exists.
     *
     * @param userId  user to subscribe
     * @param request plan and tier to subscribe to
     * @return the newly created membership
     */
    UserMembershipResponse subscribe(Long userId, SubscribeRequest request);

    /**
     * Returns the user's current active membership, reading from cache when possible.
     *
     * @param userId user to look up
     * @return active membership details
     */
    UserMembershipResponse getActiveMembership(Long userId);

    /**
     * Switches the billing plan on an existing membership and recalculates the end date.
     *
     * @param userId  user whose plan should change
     * @param request the new plan to switch to
     * @return updated membership
     */
    UserMembershipResponse changeBillingPlan(Long userId, ChangeBillingPlanRequest request);

    /**
     * Manually moves a user to a different tier.
     *
     * @param userId  user whose tier should change
     * @param request the new tier to apply
     * @return updated membership
     */
    UserMembershipResponse changeTier(Long userId, ChangeTierRequest request);

    /**
     * Applies an automatically computed tier change. No-ops if the user is already on the target tier.
     *
     * @param userId    user to update
     * @param newTierId tier to transition to
     * @return updated membership
     */
    UserMembershipResponse applyAutoTierChange(Long userId, Long newTierId);

    /**
     * Cancels the user's active membership.
     *
     * @param userId user whose membership should be cancelled
     */
    void cancel(Long userId);

    /**
     * Extends the membership end date by the plan duration if auto-renew is enabled.
     *
     * @param userId user whose membership should be renewed
     */
    void renewMembership(Long userId);
}
