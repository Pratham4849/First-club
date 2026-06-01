package com.membership.feature_order.controller;

import com.membership.common.dto.ApiResponse;
import com.membership.feature_order.dto.request.OrderRequest;
import com.membership.feature_order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/{userId}/orders")
class OrderController {

    private final OrderService orderService;

    OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    ResponseEntity<ApiResponse<Void>> record(@PathVariable Long userId,
                                             @Valid @RequestBody OrderRequest request) {
        orderService.record(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Order recorded.", null));
    }
}
