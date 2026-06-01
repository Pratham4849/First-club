package com.membership.common.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.membership.common.entity.BaseEntity;
import com.membership.feature_membership.messaging.MembershipChangedMessage;
import com.membership.feature_order.messaging.OrderPlacedMessage;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Outbox table record that holds serialized event payloads for at-least-once Kafka delivery.
 * Events are written in the same transaction as the triggering business change, then dispatched
 * by OutboxPublisherService.
 */
@Entity
@Table(name = "outbox_events", indexes = {
    @Index(name = "idx_outbox_published", columnList = "published"),
    @Index(name = "idx_outbox_created_at", columnList = "created_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvent extends BaseEntity {

    public enum OutboxEventType { ORDER_PLACED, MEMBERSHIP_CHANGED }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxEventType eventType;

    @Column(nullable = false)
    private String partitionKey;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(nullable = false)
    private boolean published = false;

    @Column
    private LocalDateTime publishedAt;

    OutboxEvent(OutboxEventType eventType, String partitionKey, String payload) {
        this.eventType = eventType;
        this.partitionKey = partitionKey;
        this.payload = payload;
    }

    /**
     * Creates an outbox event for a placed order, keyed by userId for Kafka partitioning.
     *
     * @param message  the order event to serialize
     * @param mapper   Jackson mapper used for serialization
     * @return ready-to-persist outbox record
     */
    public static OutboxEvent forOrderPlaced(OrderPlacedMessage message, ObjectMapper mapper) {
        return new OutboxEvent(OutboxEventType.ORDER_PLACED, message.userId().toString(), serialize(message, mapper));
    }

    /**
     * Creates an outbox event for a membership state change, keyed by userId for Kafka partitioning.
     *
     * @param message  the membership event to serialize
     * @param mapper   Jackson mapper used for serialization
     * @return ready-to-persist outbox record
     */
    public static OutboxEvent forMembershipChanged(MembershipChangedMessage message, ObjectMapper mapper) {
        return new OutboxEvent(OutboxEventType.MEMBERSHIP_CHANGED, message.userId().toString(), serialize(message, mapper));
    }

    private static String serialize(Object obj, ObjectMapper mapper) {
        try {
            return mapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox event payload", e);
        }
    }
}
