package com.membership.feature_membership.dto.request;

import jakarta.validation.constraints.NotNull;

public record SubscribeRequest(@NotNull Long planId, @NotNull Long tierId) {}
