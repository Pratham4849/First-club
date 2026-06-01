package com.membership.feature_membership.dto.request;

import jakarta.validation.constraints.NotNull;

public record ChangeTierRequest(@NotNull Long newTierId) {}
