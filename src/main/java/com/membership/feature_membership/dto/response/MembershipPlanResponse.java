package com.membership.feature_membership.dto.response;

import com.membership.feature_membership.enums.PlanType;

import java.math.BigDecimal;

public record MembershipPlanResponse(Long id, PlanType planType, String name, BigDecimal price, int durationDays, String description) {}
