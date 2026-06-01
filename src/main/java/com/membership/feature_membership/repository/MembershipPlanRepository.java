package com.membership.feature_membership.repository;

import com.membership.feature_membership.entity.MembershipPlan;
import com.membership.feature_membership.enums.PlanType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MembershipPlanRepository extends JpaRepository<MembershipPlan, Long> {
    Optional<MembershipPlan> findByPlanType(PlanType planType);
}
