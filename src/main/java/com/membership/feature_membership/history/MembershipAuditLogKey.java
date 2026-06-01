package com.membership.feature_membership.history;

import org.springframework.data.cassandra.core.cql.Ordering;
import org.springframework.data.cassandra.core.cql.PrimaryKeyType;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyClass;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyColumn;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@PrimaryKeyClass
public class MembershipAuditLogKey implements Serializable {

    @PrimaryKeyColumn(name = "user_id", ordinal = 0, type = PrimaryKeyType.PARTITIONED)
    private Long userId;

    @PrimaryKeyColumn(name = "occurred_at", ordinal = 1, type = PrimaryKeyType.CLUSTERED, ordering = Ordering.DESCENDING)
    private Instant occurredAt;

    @PrimaryKeyColumn(name = "event_id", ordinal = 2, type = PrimaryKeyType.CLUSTERED, ordering = Ordering.DESCENDING)
    private UUID eventId;

    public MembershipAuditLogKey() {}

    public MembershipAuditLogKey(Long userId, Instant occurredAt, UUID eventId) {
        this.userId = userId;
        this.occurredAt = occurredAt;
        this.eventId = eventId;
    }

    public Long getUserId() { return userId; }
    public Instant getOccurredAt() { return occurredAt; }
    public UUID getEventId() { return eventId; }
}
