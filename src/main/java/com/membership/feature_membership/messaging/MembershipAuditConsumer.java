package com.membership.feature_membership.messaging;

import com.membership.feature_membership.history.MembershipAuditLog;
import com.membership.feature_membership.history.MembershipAuditLogRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class MembershipAuditConsumer {

    private final MembershipAuditLogRepository auditLogRepository;

    MembershipAuditConsumer(MembershipAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @RetryableTopic(
        attempts = "3",
        backoff = @Backoff(delay = 2000, multiplier = 2.0, maxDelay = 30000),
        dltTopicSuffix = ".dlt",
        topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
        autoCreateTopics = "true"
    )
    @KafkaListener(topics = "${membership.kafka.topic.membership-changed}", groupId = "membership-audit")
    void onMembershipChanged(MembershipChangedMessage message) {
        MembershipAuditLog auditLog = new MembershipAuditLog(
            message.userId(),
            message.occurredAt(),
            message.eventId(),
            message.changeType().name(),
            message.previousPlanId(),
            message.newPlanId(),
            message.previousTierId(),
            message.newTierId(),
            message.notes()
        );
        auditLogRepository.save(auditLog);
    }

    @DltHandler
    void onMembershipChangedDlt(MembershipChangedMessage message) {
        log.error("DLT: exhausted retries for audit write — userId={} changeType={} eventId={}",
            message.userId(), message.changeType(), message.eventId());
    }
}

