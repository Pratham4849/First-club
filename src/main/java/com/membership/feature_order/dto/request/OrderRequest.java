package com.membership.feature_order.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record OrderRequest(
    @NotNull @Positive BigDecimal orderAmount,
    String description
) {}
