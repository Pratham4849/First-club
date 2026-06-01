package com.membership.feature_membership.entity;

import com.membership.common.entity.BaseEntity;
import com.membership.feature_membership.enums.CriteriaType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tier_criteria")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TierCriteria extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tier_id", nullable = false)
    private MembershipTier tier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CriteriaType criteriaType;

    // ORDER_COUNT: "5", ORDER_VALUE: "500.00", COHORT: "PREMIUM_CUSTOMER"
    @Column(nullable = false)
    private String thresholdValue;

    // Rolling window in days; null = all-time
    private Integer evaluationPeriodDays;

    private String description;

    public TierCriteria(MembershipTier tier, CriteriaType criteriaType, String thresholdValue, Integer evaluationPeriodDays) {
        this.tier = tier;
        this.criteriaType = criteriaType;
        this.thresholdValue = thresholdValue;
        this.evaluationPeriodDays = evaluationPeriodDays;
    }
}
