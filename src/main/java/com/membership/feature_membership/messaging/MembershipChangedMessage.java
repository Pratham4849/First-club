package com.membership.feature_membership.messaging;

import com.membership.feature_membership.enums.ChangeType;

import java.time.Instant;
import java.util.UUID;

public record MembershipChangedMessage(
    Long userId,
    Long previousPlanId,
    Long newPlanId,
    Long previousTierId,
    Long newTierId,
    ChangeType changeType,
    String notes,
    Instant occurredAt,
    UUID eventId
) {}
