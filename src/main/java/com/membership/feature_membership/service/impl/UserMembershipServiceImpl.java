package com.membership.feature_membership.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.membership.common.exception.AlreadySubscribedException;
import com.membership.common.exception.InvalidMembershipOperationException;
import com.membership.common.exception.ResourceNotFoundException;
import com.membership.common.outbox.OutboxEvent;
import com.membership.common.outbox.OutboxEventRepository;
import com.membership.common.util.MembershipDateUtils;
import com.membership.feature_membership.cache.MembershipCacheService;
import com.membership.feature_membership.dto.request.ChangeBillingPlanRequest;
import com.membership.feature_membership.dto.request.ChangeTierRequest;
import com.membership.feature_membership.dto.request.SubscribeRequest;
import com.membership.feature_membership.dto.response.UserMembershipResponse;
import com.membership.feature_membership.entity.MembershipPlan;
import com.membership.feature_membership.entity.MembershipTier;
import com.membership.feature_membership.entity.UserMembership;
import com.membership.feature_membership.enums.ChangeType;
import com.membership.feature_membership.enums.MembershipStatus;
import com.membership.feature_membership.factory.EntityFactory;
import com.membership.feature_membership.factory.ResponseFactory;
import com.membership.feature_membership.messaging.MembershipChangedMessage;
import com.membership.feature_membership.repository.MembershipPlanRepository;
import com.membership.feature_membership.repository.MembershipTierRepository;
import com.membership.feature_membership.repository.UserMembershipRepository;
import com.membership.feature_membership.service.UserMembershipService;
import com.membership.feature_user.entity.User;
import com.membership.feature_user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Transactional
class UserMembershipServiceImpl implements UserMembershipService {

    private final UserMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final MembershipPlanRepository planRepository;
    private final MembershipTierRepository tierRepository;
    private final EntityFactory entityFactory;
    private final ResponseFactory responseFactory;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final MembershipCacheService cacheService;

    UserMembershipServiceImpl(UserMembershipRepository membershipRepository,
                               UserRepository userRepository,
                               MembershipPlanRepository planRepository,
                               MembershipTierRepository tierRepository,
                               EntityFactory entityFactory,
                               ResponseFactory responseFactory,
                               OutboxEventRepository outboxRepository,
                               ObjectMapper objectMapper,
                               MembershipCacheService cacheService) {
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.planRepository = planRepository;
        this.tierRepository = tierRepository;
        this.entityFactory = entityFactory;
        this.responseFactory = responseFactory;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.cacheService = cacheService;
    }

    @Override
    public UserMembershipResponse subscribe(Long userId, SubscribeRequest request) {
        assertNotAlreadySubscribed(userId);
        User user = findUser(userId);
        MembershipPlan plan = findPlan(request.planId());
        MembershipTier tier = findTier(request.tierId());

        LocalDateTime now = LocalDateTime.now();
        UserMembership membership = entityFactory.newMembership(user, plan, tier, now, MembershipDateUtils.computeEndDate(plan, now));
        membershipRepository.save(membership);

        outboxRepository.save(OutboxEvent.forMembershipChanged(
            buildMessage(userId, null, plan.getId(), null, tier.getId(), ChangeType.SUBSCRIBED, "New subscription"),
            objectMapper));

        UserMembershipResponse response = responseFactory.toMembershipResponse(membership);
        cacheService.put(userId, response, membership.getEndDate());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public UserMembershipResponse getActiveMembership(Long userId) {
        return cacheService.get(userId).orElseGet(() -> loadAndCache(userId));
    }

    @Override
    public UserMembershipResponse changeBillingPlan(Long userId, ChangeBillingPlanRequest request) {
        UserMembership membership = findActiveForUpdate(userId);
        MembershipPlan newPlan = findPlan(request.newPlanId());
        assertPlanDiffers(membership, newPlan);

        Long previousPlanId = membership.getPlan().getId();
        Long tierId = membership.getTier().getId();
        membership.setPlan(newPlan);
        membership.setEndDate(MembershipDateUtils.computeEndDate(newPlan, membership.getStartDate()));

        cacheService.evict(userId);
        outboxRepository.save(OutboxEvent.forMembershipChanged(
            buildMessage(userId, previousPlanId, newPlan.getId(), tierId, tierId, ChangeType.PLAN_CHANGED, "Billing plan changed"),
            objectMapper));

        UserMembershipResponse response = responseFactory.toMembershipResponse(membership);
        cacheService.put(userId, response, membership.getEndDate());
        return response;
    }

    @Override
    public UserMembershipResponse changeTier(Long userId, ChangeTierRequest request) {
        UserMembership membership = findActiveForUpdate(userId);
        MembershipTier newTier = findTier(request.newTierId());
        assertTierDiffers(membership, newTier);

        Long planId = membership.getPlan().getId();
        Long previousTierId = membership.getTier().getId();
        membership.setTier(newTier);

        cacheService.evict(userId);
        outboxRepository.save(OutboxEvent.forMembershipChanged(
            buildMessage(userId, planId, planId, previousTierId, newTier.getId(), ChangeType.TIER_CHANGED, "Tier changed manually"),
            objectMapper));

        UserMembershipResponse response = responseFactory.toMembershipResponse(membership);
        cacheService.put(userId, response, membership.getEndDate());
        return response;
    }

    @Override
    public UserMembershipResponse applyAutoTierChange(Long userId, Long newTierId) {
        UserMembership membership = findActiveForUpdate(userId);

        if (membership.getTier().getId().equals(newTierId)) {
            return responseFactory.toMembershipResponse(membership);
        }

        MembershipTier newTier = findTier(newTierId);
        Long planId = membership.getPlan().getId();
        Long previousTierId = membership.getTier().getId();
        membership.setTier(newTier);

        cacheService.evict(userId);
        outboxRepository.save(OutboxEvent.forMembershipChanged(
            buildMessage(userId, planId, planId, previousTierId, newTierId, ChangeType.TIER_CHANGED, "Auto tier evaluation"),
            objectMapper));

        UserMembershipResponse response = responseFactory.toMembershipResponse(membership);
        cacheService.put(userId, response, membership.getEndDate());
        return response;
    }

    @Override
    public void cancel(Long userId) {
        UserMembership membership = findActiveForUpdate(userId);
        Long planId = membership.getPlan().getId();
        Long tierId = membership.getTier().getId();
        membership.setStatus(MembershipStatus.CANCELLED);

        cacheService.evict(userId);
        outboxRepository.save(OutboxEvent.forMembershipChanged(
            buildMessage(userId, planId, planId, tierId, tierId, ChangeType.CANCELLED, "User requested cancellation"),
            objectMapper));
    }

    @Override
    public void renewMembership(Long userId) {
        UserMembership membership = findActiveForUpdate(userId);
        if (!membership.isAutoRenew()) return;

        Long planId = membership.getPlan().getId();
        Long tierId = membership.getTier().getId();
        long durationDays = membership.getPlan().getDurationDays();
        membership.setEndDate(membership.getEndDate().plusDays(durationDays));

        cacheService.evict(userId);
        outboxRepository.save(OutboxEvent.forMembershipChanged(
            buildMessage(userId, planId, planId, tierId, tierId, ChangeType.RENEWED, "Auto-renewed"),
            objectMapper));
    }

    private UserMembershipResponse loadAndCache(Long userId) {
        UserMembership membership = membershipRepository.findActiveWithPlanAndTier(userId)
            .orElseThrow(() -> ResourceNotFoundException.membership(userId));
        UserMembershipResponse response = responseFactory.toMembershipResponse(membership);
        cacheService.put(userId, response, membership.getEndDate());
        return response;
    }

    private MembershipChangedMessage buildMessage(Long userId, Long prevPlanId, Long newPlanId,
                                                   Long prevTierId, Long newTierId,
                                                   ChangeType changeType, String notes) {
        return new MembershipChangedMessage(userId, prevPlanId, newPlanId, prevTierId, newTierId,
            changeType, notes, Instant.now(), UUID.randomUUID());
    }

    private void assertNotAlreadySubscribed(Long userId) {
        if (membershipRepository.existsByUserIdAndStatus(userId, MembershipStatus.ACTIVE)) {
            throw new AlreadySubscribedException(userId);
        }
    }

    private void assertPlanDiffers(UserMembership membership, MembershipPlan newPlan) {
        if (membership.getPlan().getId().equals(newPlan.getId())) {
            throw new InvalidMembershipOperationException("Already on this billing plan");
        }
    }

    private void assertTierDiffers(UserMembership membership, MembershipTier newTier) {
        if (membership.getTier().getId().equals(newTier.getId())) {
            throw new InvalidMembershipOperationException("Already on this tier");
        }
    }

    private UserMembership findActiveForUpdate(Long userId) {
        return membershipRepository.findActiveByUserIdForUpdate(userId)
            .orElseThrow(() -> ResourceNotFoundException.membership(userId));
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> ResourceNotFoundException.user(userId));
    }

    private MembershipPlan findPlan(Long planId) {
        return planRepository.findById(planId)
            .orElseThrow(() -> ResourceNotFoundException.plan(planId));
    }

    private MembershipTier findTier(Long tierId) {
        return tierRepository.findById(tierId)
            .orElseThrow(() -> ResourceNotFoundException.tier(tierId));
    }
}
