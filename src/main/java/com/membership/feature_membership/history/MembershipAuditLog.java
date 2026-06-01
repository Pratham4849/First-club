package com.membership.feature_membership.history;

import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("membership_audit_log")
public class MembershipAuditLog {

    @PrimaryKey
    private MembershipAuditLogKey key;

    @Column("change_type")
    private String changeType;

    @Column("previous_plan_id")
    private Long previousPlanId;

    @Column("new_plan_id")
    private Long newPlanId;

    @Column("previous_tier_id")
    private Long previousTierId;

    @Column("new_tier_id")
    private Long newTierId;

    @Column("notes")
    private String notes;

    public MembershipAuditLog() {}

    public MembershipAuditLog(Long userId, Instant occurredAt, UUID eventId, String changeType,
                               Long previousPlanId, Long newPlanId, Long previousTierId, Long newTierId,
                               String notes) {
        this.key = new MembershipAuditLogKey(userId, occurredAt, eventId);
        this.changeType = changeType;
        this.previousPlanId = previousPlanId;
        this.newPlanId = newPlanId;
        this.previousTierId = previousTierId;
        this.newTierId = newTierId;
        this.notes = notes;
    }

    public MembershipAuditLogKey getKey() { return key; }
    public String getChangeType() { return changeType; }
    public Long getPreviousPlanId() { return previousPlanId; }
    public Long getNewPlanId() { return newPlanId; }
    public Long getPreviousTierId() { return previousTierId; }
    public Long getNewTierId() { return newTierId; }
    public String getNotes() { return notes; }
}
