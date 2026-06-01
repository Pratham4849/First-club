package com.membership.feature_membership.service.impl;

import com.membership.common.constants.ShedLockConstants;
import com.membership.feature_membership.repository.UserMembershipRepository;
import com.membership.feature_membership.service.MembershipRenewalService;
import com.membership.feature_membership.service.UserMembershipService;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Daily job that renews memberships that are expiring within the configured window.
 * Each renewal runs in its own transaction so a single failure doesn't abort the batch.
 */
@Slf4j
@Service
class MembershipRenewalServiceImpl implements MembershipRenewalService {

    private final UserMembershipRepository membershipRepository;
    private final UserMembershipService userMembershipService;
    private final long renewalWindowHours;

    MembershipRenewalServiceImpl(UserMembershipRepository membershipRepository,
                                  UserMembershipService userMembershipService,
                                  @Value("${membership.renewal.window-hours:24}") long renewalWindowHours) {
        this.membershipRepository = membershipRepository;
        this.userMembershipService = userMembershipService;
        this.renewalWindowHours = renewalWindowHours;
    }

    /** Finds memberships due within the renewal window and renews each one individually. */
    @Override
    @Scheduled(cron = "0 0 2 * * *")
    @SchedulerLock(name = ShedLockConstants.MEMBERSHIP_RENEWAL, lockAtLeastFor = "PT1H", lockAtMostFor = "PT2H")
    public void renewExpiringMemberships() {
        LocalDateTime threshold = LocalDateTime.now().plusHours(renewalWindowHours);
        List<Long> userIds = membershipRepository.findUserIdsDueForRenewal(threshold);

        if (userIds.isEmpty()) {
            log.debug("Renewal: no memberships due within {} hours", renewalWindowHours);
            return;
        }

        log.info("Renewal: processing {} membership(s) due for renewal", userIds.size());
        int succeeded = 0;
        int failed = 0;

        for (Long userId : userIds) {
            try {
                userMembershipService.renewMembership(userId);
                succeeded++;
            } catch (Exception e) {
                log.error("Renewal: failed for userId={}: {}", userId, e.getMessage());
                failed++;
            }
        }
        log.info("Renewal: completed — succeeded={} failed={}", succeeded, failed);
    }
}
