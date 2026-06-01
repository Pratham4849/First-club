package com.membership.feature_membership.service.impl;

import com.membership.common.constants.FeatureFlagConstants;
import com.membership.common.constants.MetricConstants;
import com.membership.common.constants.ShedLockConstants;
import com.membership.feature_membership.entity.MembershipTier;
import com.membership.feature_membership.repository.MembershipTierRepository;
import com.membership.feature_membership.repository.UserMembershipRepository;
import com.membership.feature_membership.service.TierEvaluationService;
import com.membership.feature_membership.service.UserMembershipService;
import com.membership.feature_membership.strategy.TierEvaluationEngine;
import io.getunleash.Unleash;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Evaluates membership tier eligibility for individual users and in bulk on a schedule. */
@Slf4j
@Service
class TierEvaluationServiceImpl implements TierEvaluationService {

    private final UserMembershipRepository membershipRepository;
    private final MembershipTierRepository tierRepository;
    private final TierEvaluationEngine evaluationEngine;
    private final UserMembershipService membershipService;
    private final Unleash unleash;
    private final Counter evaluationCounter;
    private final Counter promotionCounter;

    TierEvaluationServiceImpl(UserMembershipRepository membershipRepository,
                               MembershipTierRepository tierRepository,
                               TierEvaluationEngine evaluationEngine,
                               UserMembershipService membershipService,
                               Unleash unleash,
                               MeterRegistry meterRegistry) {
        this.membershipRepository = membershipRepository;
        this.tierRepository = tierRepository;
        this.evaluationEngine = evaluationEngine;
        this.membershipService = membershipService;
        this.unleash = unleash;
        this.evaluationCounter = meterRegistry.counter(MetricConstants.TIER_EVALUATIONS);
        this.promotionCounter = meterRegistry.counter(MetricConstants.TIER_PROMOTIONS);
    }

    /**
     * Evaluates the best tier for a single user and applies it if it differs from the current one.
     *
     * @param userId user to evaluate
     */
    @Override
    @Transactional
    public void evaluateUserTier(Long userId) {
        List<MembershipTier> tiers = tierRepository.findAllWithCriteriaOrderedByRank();
        evaluationCounter.increment();
        findBestTierForUser(userId, tiers).ifPresent(best -> {
            membershipService.applyAutoTierChange(userId, best.getId());
            promotionCounter.increment();
        });
    }

    /**
     * Scheduled bulk job that re-evaluates tiers for all active members.
     * Guarded by the tier.bulk-evaluation.enabled feature flag and a distributed ShedLock.
     */
    @Override
    @Scheduled(cron = "${membership.tier.evaluation.cron}")
    @SchedulerLock(name = ShedLockConstants.TIER_BULK_EVALUATION, lockAtLeastFor = "PT55M", lockAtMostFor = "PT1H")
    public void evaluateAllActiveMembers() {
        if (!unleash.isEnabled(FeatureFlagConstants.TIER_BULK_EVALUATION_ENABLED, true)) {
            log.info("Tier bulk evaluation disabled via feature flag — skipping");
            return;
        }

        List<MembershipTier> tiers = tierRepository.findAllWithCriteriaOrderedByRank();
        List<Long> userIds = membershipRepository.findAllActiveUserIds();
        log.info("Starting bulk tier evaluation for {} active members", userIds.size());

        int succeeded = 0;
        int failed = 0;
        for (Long userId : userIds) {
            try {
                evaluateUserTierWithTiers(userId, tiers);
                succeeded++;
            } catch (Exception e) {
                log.error("Tier evaluation failed for userId={}: {}", userId, e.getMessage());
                failed++;
            }
        }
        log.info("Bulk tier evaluation complete — succeeded={}, failed={}", succeeded, failed);
    }

    private void evaluateUserTierWithTiers(Long userId, List<MembershipTier> tiers) {
        evaluationCounter.increment();
        findBestTierForUser(userId, tiers).ifPresent(best -> {
            membershipService.applyAutoTierChange(userId, best.getId());
            promotionCounter.increment();
        });
    }

    private Optional<MembershipTier> findBestTierForUser(Long userId, List<MembershipTier> tiers) {
        return tiers.stream()
            .filter(tier -> evaluationEngine.userQualifiesForTier(userId, tier))
            .max(Comparator.comparingInt(MembershipTier::getSortOrder));
    }
}
