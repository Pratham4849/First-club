package com.membership.feature_membership.dto.response;

import com.membership.feature_membership.enums.BenefitType;

public record TierBenefitResponse(Long id, BenefitType benefitType, String benefitValue, String description) {}
