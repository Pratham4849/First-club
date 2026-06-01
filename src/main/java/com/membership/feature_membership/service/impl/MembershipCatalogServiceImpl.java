package com.membership.feature_membership.service.impl;

import com.membership.common.constants.CacheConstants;
import com.membership.feature_membership.dto.response.MembershipPlanResponse;
import com.membership.feature_membership.dto.response.MembershipTierResponse;
import com.membership.feature_membership.factory.ResponseFactory;
import com.membership.feature_membership.repository.MembershipPlanRepository;
import com.membership.feature_membership.repository.MembershipTierRepository;
import com.membership.feature_membership.service.MembershipCatalogService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Reads membership plans and tiers for catalog display. Results are cached in-process. */
@Service
@Transactional(readOnly = true)
class MembershipCatalogServiceImpl implements MembershipCatalogService {

    private final MembershipPlanRepository planRepository;
    private final MembershipTierRepository tierRepository;
    private final ResponseFactory responseFactory;

    MembershipCatalogServiceImpl(MembershipPlanRepository planRepository,
                                  MembershipTierRepository tierRepository,
                                  ResponseFactory responseFactory) {
        this.planRepository = planRepository;
        this.tierRepository = tierRepository;
        this.responseFactory = responseFactory;
    }

    /**
     * Returns all available membership plans.
     *
     * @return list of plan response DTOs, served from cache after first load
     */
    @Override
    @Cacheable(CacheConstants.MEMBERSHIP_PLANS)
    public List<MembershipPlanResponse> getAllPlans() {
        return responseFactory.toPlanResponseList(planRepository.findAll());
    }

    /**
     * Returns all membership tiers with their active benefits.
     *
     * @return list of tier response DTOs, served from cache after first load
     */
    @Override
    @Cacheable(CacheConstants.MEMBERSHIP_TIERS)
    public List<MembershipTierResponse> getAllTiers() {
        return responseFactory.toTierResponseList(tierRepository.findAllWithBenefitsOrderedByRank());
    }
}
