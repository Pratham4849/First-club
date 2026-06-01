package com.membership.feature_membership.dto.response;

import com.membership.feature_membership.enums.ChangeType;

import java.time.Instant;
import java.util.UUID;

public record MembershipHistoryResponse(
    UUID eventId,
    ChangeType changeType,
    Long previousPlanId,
    Long newPlanId,
    Long previousTierId,
    Long newTierId,
    String notes,
    Instant occurredAt
) {}
