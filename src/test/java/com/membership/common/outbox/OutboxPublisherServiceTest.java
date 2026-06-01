package com.membership.common.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.membership.feature_membership.messaging.MembershipChangedMessage;
import com.membership.feature_membership.messaging.MembershipEventProducer;
import com.membership.feature_order.messaging.OrderEventProducer;
import com.membership.feature_order.messaging.OrderPlacedMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static com.membership.feature_membership.enums.ChangeType.SUBSCRIBED;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherServiceTest {

    @Mock OutboxEventRepository outboxRepository;
    @Mock OrderEventProducer orderEventProducer;
    @Mock MembershipEventProducer membershipEventProducer;

    private OutboxPublisherService publisher;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        publisher = new OutboxPublisherService(outboxRepository, orderEventProducer, membershipEventProducer, objectMapper);
    }

    @Test
    void publishesPendingOrderEvent() throws Exception {
        OrderPlacedMessage msg = new OrderPlacedMessage(1L, 10L, new java.math.BigDecimal("99.99"), Instant.now());
        OutboxEvent event = stubOrderEvent(msg);
        when(outboxRepository.findPendingOrderedByCreatedAt()).thenReturn(List.of(event));
        when(outboxRepository.markPublished(any(), any())).thenReturn(1);

        publisher.publishPending();

        verify(orderEventProducer).publish(any(OrderPlacedMessage.class));
        verify(outboxRepository).markPublished(eq(event.getId()), any(LocalDateTime.class));
    }

    @Test
    void publishesPendingMembershipChangedEvent() throws Exception {
        MembershipChangedMessage msg = new MembershipChangedMessage(
            2L, 1L, 2L, 1L, 2L, SUBSCRIBED, "test", Instant.now(), UUID.randomUUID());
        OutboxEvent event = stubMembershipEvent(msg);
        when(outboxRepository.findPendingOrderedByCreatedAt()).thenReturn(List.of(event));
        when(outboxRepository.markPublished(any(), any())).thenReturn(1);

        publisher.publishPending();

        verify(membershipEventProducer).publish(any(MembershipChangedMessage.class));
        verify(outboxRepository).markPublished(eq(event.getId()), any(LocalDateTime.class));
    }

    @Test
    void skipsWhenNoPendingEvents() {
        when(outboxRepository.findPendingOrderedByCreatedAt()).thenReturn(List.of());

        publisher.publishPending();

        verifyNoInteractions(orderEventProducer, membershipEventProducer);
        verify(outboxRepository, never()).markPublished(any(), any());
    }

    @Test
    void skipsMarkPublishedLogWhenAnotherInstanceBeat() throws Exception {
        OrderPlacedMessage msg = new OrderPlacedMessage(1L, 10L, new java.math.BigDecimal("50.00"), Instant.now());
        OutboxEvent event = stubOrderEvent(msg);
        when(outboxRepository.findPendingOrderedByCreatedAt()).thenReturn(List.of(event));
        when(outboxRepository.markPublished(any(), any())).thenReturn(0);

        publisher.publishPending();

        // producer was still called, markPublished returned 0 (another instance won the CAS)
        verify(orderEventProducer).publish(any(OrderPlacedMessage.class));
        verify(outboxRepository).markPublished(eq(event.getId()), any(LocalDateTime.class));
    }

    @Test
    void continuesProcessingRemainingEventsWhenOneFails() throws Exception {
        OrderPlacedMessage msg1 = new OrderPlacedMessage(1L, 10L, new java.math.BigDecimal("10.00"), Instant.now());
        OrderPlacedMessage msg2 = new OrderPlacedMessage(2L, 11L, new java.math.BigDecimal("20.00"), Instant.now());
        OutboxEvent event1 = stubOrderEvent(msg1);
        OutboxEvent event2 = stubOrderEvent(msg2);
        when(outboxRepository.findPendingOrderedByCreatedAt()).thenReturn(List.of(event1, event2));
        doThrow(new RuntimeException("Kafka down")).when(orderEventProducer).publish(any());

        publisher.publishPending();

        // both events attempted; markPublished not called because dispatch threw for each
        verify(orderEventProducer, times(2)).publish(any());
        verify(outboxRepository, never()).markPublished(any(), any());
    }

    private OutboxEvent stubOrderEvent(OrderPlacedMessage msg) throws Exception {
        String json = objectMapper.writeValueAsString(msg);
        OutboxEvent event = new OutboxEvent(OutboxEvent.OutboxEventType.ORDER_PLACED, "1", json);
        return event;
    }

    private OutboxEvent stubMembershipEvent(MembershipChangedMessage msg) throws Exception {
        String json = objectMapper.writeValueAsString(msg);
        return new OutboxEvent(OutboxEvent.OutboxEventType.MEMBERSHIP_CHANGED, "2", json);
    }
}
