package com.membership.feature_membership.entity;

import com.membership.common.entity.BaseEntity;
import com.membership.feature_membership.enums.BenefitType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tier_benefits")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TierBenefit extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tier_id", nullable = false)
    private MembershipTier tier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BenefitType benefitType;

    // FREE_DELIVERY: min order amount ("50" = free if order > $50, "0" = always free)
    // DISCOUNT: percentage ("10" = 10% off)
    @Column(name = "benefit_value")
    private String benefitValue;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    public TierBenefit(MembershipTier tier, BenefitType benefitType, String benefitValue, String description) {
        this.tier = tier;
        this.benefitType = benefitType;
        this.benefitValue = benefitValue;
        this.description = description;
    }
}
