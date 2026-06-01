package com.membership.feature_order.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.membership.common.exception.ResourceNotFoundException;
import com.membership.common.outbox.OutboxEvent;
import com.membership.common.outbox.OutboxEventRepository;
import com.membership.feature_order.dto.request.OrderRequest;
import com.membership.feature_order.entity.UserOrder;
import com.membership.feature_order.messaging.OrderPlacedMessage;
import com.membership.feature_order.repository.UserOrderRepository;
import com.membership.feature_order.service.OrderService;
import com.membership.feature_user.entity.User;
import com.membership.feature_user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;

@Service
class OrderServiceImpl implements OrderService {

    private final UserRepository userRepository;
    private final UserOrderRepository orderRepository;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    OrderServiceImpl(UserRepository userRepository,
                     UserOrderRepository orderRepository,
                     OutboxEventRepository outboxRepository,
                     ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void record(Long userId, OrderRequest request) {
        User user = findUser(userId);
        UserOrder order = orderRepository.save(buildOrder(user, request));
        OrderPlacedMessage message = new OrderPlacedMessage(userId, order.getId(), request.orderAmount(), Instant.now());
        outboxRepository.save(OutboxEvent.forOrderPlaced(message, objectMapper));
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> ResourceNotFoundException.user(userId));
    }

    private UserOrder buildOrder(User user, OrderRequest request) {
        return new UserOrder(user, request.orderAmount(), LocalDateTime.now(), request.description());
    }
}

