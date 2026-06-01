package com.membership.feature_membership.entity;

import com.membership.common.entity.BaseEntity;
import com.membership.feature_membership.enums.PlanType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "membership_plans")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MembershipPlan extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true)
    private PlanType planType;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int durationDays;

    private String description;

    @Setter
    @Column(nullable = false)
    private boolean active = true;

    public MembershipPlan(PlanType planType, String name, BigDecimal price, int durationDays, String description) {
        this.planType = planType;
        this.name = name;
        this.price = price;
        this.durationDays = durationDays;
        this.description = description;
    }
}
