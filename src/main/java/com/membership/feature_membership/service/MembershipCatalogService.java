package com.membership.feature_membership.service;

import com.membership.feature_membership.dto.response.MembershipPlanResponse;
import com.membership.feature_membership.dto.response.MembershipTierResponse;

import java.util.List;

/** Provides read-only catalog data for available plans and tiers. */
public interface MembershipCatalogService {

    /**
     * Returns all membership plans available for subscription.
     *
     * @return list of plans
     */
    List<MembershipPlanResponse> getAllPlans();

    /**
     * Returns all membership tiers with their active benefits.
     *
     * @return list of tiers ordered by rank
     */
    List<MembershipTierResponse> getAllTiers();
}
