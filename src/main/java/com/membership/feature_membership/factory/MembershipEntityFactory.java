package com.membership.feature_membership.factory;

import com.membership.feature_membership.entity.*;
import com.membership.feature_membership.enums.MembershipStatus;
import com.membership.feature_user.entity.User;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
class MembershipEntityFactory implements EntityFactory {

    @Override
    public UserMembership newMembership(User user, MembershipPlan plan, MembershipTier tier,
                                        LocalDateTime startDate, LocalDateTime endDate) {
        return new UserMembership(user, plan, tier, MembershipStatus.ACTIVE, startDate, endDate);
    }
}
