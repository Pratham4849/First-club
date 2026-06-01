package com.membership.feature_membership.dto.response;

import com.membership.feature_membership.enums.TierType;

import java.util.List;

public record MembershipTierResponse(Long id, TierType tierType, String name, String description, int sortOrder, List<TierBenefitResponse> benefits) {}
