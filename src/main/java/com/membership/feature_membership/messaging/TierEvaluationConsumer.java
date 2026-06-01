package com.membership.feature_membership.messaging;

import com.membership.feature_membership.service.TierEvaluationService;
import com.membership.feature_order.messaging.OrderPlacedMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class TierEvaluationConsumer {

    private final TierEvaluationService tierEvaluationService;

    TierEvaluationConsumer(TierEvaluationService tierEvaluationService) {
        this.tierEvaluationService = tierEvaluationService;
    }

    @RetryableTopic(
        attempts = "4",
        backoff = @Backoff(delay = 1000, multiplier = 2.0, maxDelay = 30000),
        dltTopicSuffix = ".dlt",
        topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
        autoCreateTopics = "true"
    )
    @KafkaListener(topics = "${membership.kafka.topic.orders}", groupId = "membership-tier-eval")
    void onOrderPlaced(OrderPlacedMessage message) {
        tierEvaluationService.evaluateUserTier(message.userId());
    }

    @DltHandler
    void onOrderPlacedDlt(OrderPlacedMessage message) {
        log.error("DLT: exhausted retries for tier evaluation — userId={} orderId={}", message.userId(), message.orderId());
    }
}

