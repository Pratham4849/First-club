package com.membership.feature_order.messaging;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OrderEventProducer {

    private final KafkaTemplate<String, OrderPlacedMessage> kafkaTemplate;
    private final String ordersTopic;

    OrderEventProducer(KafkaTemplate<String, OrderPlacedMessage> kafkaTemplate,
                       @Value("${membership.kafka.topic.orders}") String ordersTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.ordersTopic = ordersTopic;
    }

    public void publish(OrderPlacedMessage message) {
        kafkaTemplate.send(ordersTopic, message.userId().toString(), message)
            .whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to publish OrderPlacedMessage for userId={}: {}", message.userId(), ex.getMessage());
                }
            });
    }
}

