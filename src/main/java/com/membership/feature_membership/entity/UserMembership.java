package com.membership.feature_membership.entity;

import com.membership.common.entity.BaseEntity;
import com.membership.feature_membership.enums.MembershipStatus;
import com.membership.feature_user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_memberships", indexes = {
    @Index(name = "idx_user_memberships_user_id", columnList = "user_id"),
    @Index(name = "idx_user_memberships_status", columnList = "status"),
    @Index(name = "idx_user_memberships_end_date", columnList = "end_date")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserMembership extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private MembershipPlan plan;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tier_id", nullable = false)
    private MembershipTier tier;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MembershipStatus status;

    @Column(nullable = false)
    private LocalDateTime startDate;

    @Setter
    @Column(nullable = false)
    private LocalDateTime endDate;

    @Setter
    @Column(nullable = false)
    private boolean autoRenew = true;

    @Version
    private Long version;

    public UserMembership(User user, MembershipPlan plan, MembershipTier tier,
                          MembershipStatus status, LocalDateTime startDate, LocalDateTime endDate) {
        this.user = user;
        this.plan = plan;
        this.tier = tier;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
    }
}
