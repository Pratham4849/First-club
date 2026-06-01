package com.membership.feature_order.service;

import com.membership.feature_order.dto.request.OrderRequest;

public interface OrderService {
    void record(Long userId, OrderRequest request);
}
