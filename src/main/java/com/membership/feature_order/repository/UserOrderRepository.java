package com.membership.feature_order.repository;

import com.membership.feature_order.entity.UserOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface UserOrderRepository extends JpaRepository<UserOrder, Long> {

    /**
     * Counts orders placed by a user on or after the given date, used for tier criteria evaluation.
     *
     * @param userId user to count for
     * @param since  lower bound for order date (inclusive)
     * @return number of qualifying orders
     */
    @Query("SELECT COUNT(o) FROM UserOrder o WHERE o.user.id = :userId AND o.orderDate >= :since")
    long countByUserIdSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    /**
     * Sums order amounts placed by a user on or after the given date, used for tier criteria evaluation.
     * Returns zero (via COALESCE) when no orders exist in the window.
     *
     * @param userId user to sum for
     * @param since  lower bound for order date (inclusive)
     * @return total order value, or BigDecimal.ZERO if none
     */
    @Query("SELECT COALESCE(SUM(o.orderAmount), 0) FROM UserOrder o WHERE o.user.id = :userId AND o.orderDate >= :since")
    BigDecimal sumAmountByUserIdSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);
}
