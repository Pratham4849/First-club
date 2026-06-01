package com.membership.common.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.membership.common.constants.ShedLockConstants;
import com.membership.feature_membership.messaging.MembershipChangedMessage;
import com.membership.feature_membership.messaging.MembershipEventProducer;
import com.membership.feature_order.messaging.OrderEventProducer;
import com.membership.feature_order.messaging.OrderPlacedMessage;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Polls the outbox table for unpublished events and dispatches them to Kafka.
 * Uses a CAS markPublished to safely handle concurrent instances without double-publish.
 */
@Slf4j
@Service
public class OutboxPublisherService {

    private final OutboxEventRepository outboxRepository;
    private final OrderEventProducer orderEventProducer;
    private final MembershipEventProducer membershipEventProducer;
    private final ObjectMapper objectMapper;

    OutboxPublisherService(OutboxEventRepository outboxRepository,
                           OrderEventProducer orderEventProducer,
                           MembershipEventProducer membershipEventProducer,
                           ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.orderEventProducer = orderEventProducer;
        this.membershipEventProducer = membershipEventProducer;
        this.objectMapper = objectMapper;
    }

    /** Reads all pending outbox events and publishes each to its Kafka topic. */
    @Scheduled(fixedDelayString = "${outbox.publish.interval-ms:5000}")
    @SchedulerLock(name = ShedLockConstants.OUTBOX_PUBLISHER, lockAtLeastFor = "PT4S", lockAtMostFor = "PT30S")
    public void publishPending() {
        List<OutboxEvent> pending = outboxRepository.findPendingOrderedByCreatedAt();
        if (pending.isEmpty()) return;

        log.debug("Outbox: processing {} pending event(s)", pending.size());
        for (OutboxEvent event : pending) {
            try {
                dispatch(event);
                int updated = outboxRepository.markPublished(event.getId(), LocalDateTime.now());
                if (updated == 0) {
                    log.debug("Outbox: event id={} already published by another instance", event.getId());
                }
            } catch (Exception e) {
                log.error("Outbox: failed to publish event id={} type={}: {}", event.getId(), event.getEventType(), e.getMessage());
            }
        }
    }

    private void dispatch(OutboxEvent event) throws Exception {
        switch (event.getEventType()) {
            case ORDER_PLACED -> {
                OrderPlacedMessage msg = objectMapper.readValue(event.getPayload(), OrderPlacedMessage.class);
                orderEventProducer.publish(msg);
            }
            case MEMBERSHIP_CHANGED -> {
                MembershipChangedMessage msg = objectMapper.readValue(event.getPayload(), MembershipChangedMessage.class);
                membershipEventProducer.publish(msg);
            }
        }
    }
}
