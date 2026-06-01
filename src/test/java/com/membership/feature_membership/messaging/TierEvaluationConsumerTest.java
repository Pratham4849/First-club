package com.membership.feature_membership.messaging;

import com.membership.feature_membership.service.TierEvaluationService;
import com.membership.feature_order.messaging.OrderPlacedMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TierEvaluationConsumerTest {

    @Mock TierEvaluationService tierEvaluationService;

    private TierEvaluationConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new TierEvaluationConsumer(tierEvaluationService);
    }

    @Test
    void delegatesToEvaluationServiceWithCorrectUserId() {
        OrderPlacedMessage msg = new OrderPlacedMessage(42L, 7L, new BigDecimal("149.99"), Instant.now());

        consumer.onOrderPlaced(msg);

        verify(tierEvaluationService).evaluateUserTier(42L);
        verifyNoMoreInteractions(tierEvaluationService);
    }

    @Test
    void propagatesExceptionForRetryMechanism() {
        OrderPlacedMessage msg = new OrderPlacedMessage(1L, 2L, BigDecimal.TEN, Instant.now());
        doThrow(new RuntimeException("Evaluation failure")).when(tierEvaluationService).evaluateUserTier(1L);

        assertThatThrownBy(() -> consumer.onOrderPlaced(msg))
            .isInstanceOf(RuntimeException.class)
            .hasMessage("Evaluation failure");
    }

    @Test
    void dltHandlerLogsWithoutThrowing() {
        OrderPlacedMessage msg = new OrderPlacedMessage(99L, 88L, BigDecimal.ONE, Instant.now());

        consumer.onOrderPlacedDlt(msg);

        verifyNoInteractions(tierEvaluationService);
    }
}
