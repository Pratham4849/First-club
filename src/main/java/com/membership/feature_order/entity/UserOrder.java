package com.membership.feature_order.entity;

import com.membership.common.entity.BaseEntity;
import com.membership.feature_user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_orders", indexes = {
    @Index(name = "idx_user_orders_user_id", columnList = "user_id"),
    @Index(name = "idx_user_orders_date", columnList = "order_date")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserOrder extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal orderAmount;

    @Column(nullable = false)
    private LocalDateTime orderDate;

    private String description;

    public UserOrder(User user, BigDecimal orderAmount, LocalDateTime orderDate, String description) {
        this.user = user;
        this.orderAmount = orderAmount;
        this.orderDate = orderDate;
        this.description = description;
    }
}
