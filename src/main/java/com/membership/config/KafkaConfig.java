package com.membership.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaRetryTopic;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@EnableKafkaRetryTopic
class KafkaConfig {

    @Value("${membership.kafka.topic.orders}")
    private String ordersTopic;

    @Value("${membership.kafka.topic.membership-changed}")
    private String membershipChangedTopic;

    @Bean
    NewTopic ordersPlacedTopic() {
        return TopicBuilder.name(ordersTopic).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic membershipsChangedTopic() {
        return TopicBuilder.name(membershipChangedTopic).partitions(3).replicas(1).build();
    }
}

