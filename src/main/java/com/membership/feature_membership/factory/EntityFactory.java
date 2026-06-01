package com.membership.feature_membership.factory;

import com.membership.feature_membership.entity.*;
import com.membership.feature_membership.enums.MembershipStatus;
import com.membership.feature_user.entity.User;

import java.time.LocalDateTime;

/** Creates new membership entity instances with initial field values. */
public interface EntityFactory {

    /**
     * Builds a new active UserMembership for the given user, plan, and tier.
     *
     * @param user      the subscribing user
     * @param plan      billing plan to assign
     * @param tier      membership tier to assign
     * @param startDate when the membership becomes effective
     * @param endDate   computed expiry based on plan duration
     * @return unsaved membership entity ready for persistence
     */
    UserMembership newMembership(User user, MembershipPlan plan, MembershipTier tier,
                                  LocalDateTime startDate, LocalDateTime endDate);
}
