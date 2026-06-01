package com.membership.feature_membership.factory;

import com.membership.feature_membership.dto.response.*;
import com.membership.feature_membership.entity.*;
import com.membership.feature_membership.history.MembershipAuditLog;

import java.util.List;

/** Maps domain entities to response DTOs used in API responses. */
public interface ResponseFactory {

    /** @return plan DTO from the given entity */
    MembershipPlanResponse toPlanResponse(MembershipPlan plan);

    /** @return benefit DTO from the given entity */
    TierBenefitResponse toBenefitResponse(TierBenefit benefit);

    /** @return tier DTO including only active benefits */
    MembershipTierResponse toTierResponse(MembershipTier tier);

    /**
     * Builds the full membership response including plan, tier, active benefits, and days remaining.
     *
     * @param membership fully loaded membership entity
     * @return response DTO
     */
    UserMembershipResponse toMembershipResponse(UserMembership membership);

    /** @return history entry DTO from a Cassandra audit log record */
    MembershipHistoryResponse toHistoryResponse(MembershipAuditLog log);

    /** @return list of plan DTOs mapped from all given entities */
    List<MembershipPlanResponse> toPlanResponseList(List<MembershipPlan> plans);

    /** @return list of tier DTOs mapped from all given entities */
    List<MembershipTierResponse> toTierResponseList(List<MembershipTier> tiers);
}
