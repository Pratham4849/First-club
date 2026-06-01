package com.membership.feature_order.messaging;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderPlacedMessage(
    Long userId,
    Long orderId,
    BigDecimal amount,
    Instant occurredAt
) {}
