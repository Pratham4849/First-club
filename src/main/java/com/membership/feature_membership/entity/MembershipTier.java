package com.membership.feature_membership.entity;

import com.membership.common.entity.BaseEntity;
import com.membership.feature_membership.enums.TierType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "membership_tiers")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MembershipTier extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true)
    private TierType tierType;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(nullable = false)
    private int sortOrder;

    // false = OR logic (any criterion suffices); true = AND logic (all must pass)
    @Column(nullable = false)
    private boolean requireAllCriteria = false;

    @OneToMany(mappedBy = "tier", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<TierBenefit> benefits = new ArrayList<>();

    @OneToMany(mappedBy = "tier", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<TierCriteria> criteria = new ArrayList<>();

    public MembershipTier(TierType tierType, String name, String description, int sortOrder, boolean requireAllCriteria) {
        this.tierType = tierType;
        this.name = name;
        this.description = description;
        this.sortOrder = sortOrder;
        this.requireAllCriteria = requireAllCriteria;
    }
}
