package com.membership.feature_membership.messaging;

import com.membership.feature_membership.enums.ChangeType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
public class MembershipEventProducer {

    private final KafkaTemplate<String, MembershipChangedMessage> kafkaTemplate;
    private final String membershipChangedTopic;

    MembershipEventProducer(KafkaTemplate<String, MembershipChangedMessage> kafkaTemplate,
                             @Value("${membership.kafka.topic.membership-changed}") String membershipChangedTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.membershipChangedTopic = membershipChangedTopic;
    }

    public void publish(Long userId, Long previousPlanId, Long newPlanId,
                        Long previousTierId, Long newTierId, ChangeType changeType, String notes) {
        publish(new MembershipChangedMessage(
            userId, previousPlanId, newPlanId, previousTierId, newTierId,
            changeType, notes, Instant.now(), UUID.randomUUID()
        ));
    }

    public void publish(MembershipChangedMessage message) {
        kafkaTemplate.send(membershipChangedTopic, message.userId().toString(), message)
            .whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to publish MembershipChangedMessage for userId={}: {}", message.userId(), ex.getMessage());
                }
            });
    }
}

