package com.membership.feature_membership.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.membership.feature_membership.enums.MembershipStatus;

import java.time.LocalDateTime;
import java.util.List;

public record UserMembershipResponse(
    Long id,
    Long userId,
    MembershipPlanResponse plan,
    MembershipTierResponse tier,
    MembershipStatus status,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime startDate,
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime endDate,
    boolean autoRenew,
    long daysRemaining,
    List<TierBenefitResponse> activeBenefits
) {}
