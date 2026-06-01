package com.membership.feature_membership.dto.request;

import jakarta.validation.constraints.NotNull;

public record ChangeBillingPlanRequest(@NotNull Long newPlanId) {}
