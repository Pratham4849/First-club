package com.membership.feature_membership.factory;

import com.membership.common.util.MembershipDateUtils;
import com.membership.feature_membership.dto.response.*;
import com.membership.feature_membership.entity.*;
import com.membership.feature_membership.enums.ChangeType;
import com.membership.feature_membership.history.MembershipAuditLog;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
class MembershipResponseFactory implements ResponseFactory {

    @Override
    public MembershipPlanResponse toPlanResponse(MembershipPlan plan) {
        return new MembershipPlanResponse(plan.getId(), plan.getPlanType(), plan.getName(),
            plan.getPrice(), plan.getDurationDays(), plan.getDescription());
    }

    @Override
    public TierBenefitResponse toBenefitResponse(TierBenefit benefit) {
        return new TierBenefitResponse(benefit.getId(), benefit.getBenefitType(),
            benefit.getBenefitValue(), benefit.getDescription());
    }

    @Override
    public MembershipTierResponse toTierResponse(MembershipTier tier) {
        List<TierBenefitResponse> benefits = tier.getBenefits().stream()
            .filter(TierBenefit::isActive)
            .map(this::toBenefitResponse)
            .toList();
        return new MembershipTierResponse(tier.getId(), tier.getTierType(), tier.getName(),
            tier.getDescription(), tier.getSortOrder(), benefits);
    }

    @Override
    public UserMembershipResponse toMembershipResponse(UserMembership membership) {
        List<TierBenefitResponse> activeBenefits = membership.getTier().getBenefits().stream()
            .filter(TierBenefit::isActive)
            .map(this::toBenefitResponse)
            .toList();

        return new UserMembershipResponse(
            membership.getId(),
            membership.getUser().getId(),
            toPlanResponse(membership.getPlan()),
            toTierResponse(membership.getTier()),
            membership.getStatus(),
            membership.getStartDate(),
            membership.getEndDate(),
            membership.isAutoRenew(),
            MembershipDateUtils.computeDaysRemaining(membership.getEndDate()),
            activeBenefits
        );
    }

    @Override
    public MembershipHistoryResponse toHistoryResponse(MembershipAuditLog log) {
        return new MembershipHistoryResponse(
            log.getKey().getEventId(),
            ChangeType.valueOf(log.getChangeType()),
            log.getPreviousPlanId(),
            log.getNewPlanId(),
            log.getPreviousTierId(),
            log.getNewTierId(),
            log.getNotes(),
            log.getKey().getOccurredAt()
        );
    }

    @Override
    public List<MembershipPlanResponse> toPlanResponseList(List<MembershipPlan> plans) {
        return plans.stream().map(this::toPlanResponse).toList();
    }

    @Override
    public List<MembershipTierResponse> toTierResponseList(List<MembershipTier> tiers) {
        return tiers.stream().map(this::toTierResponse).toList();
    }
}
