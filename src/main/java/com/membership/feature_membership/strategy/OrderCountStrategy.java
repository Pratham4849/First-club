package com.membership.feature_membership.strategy;

import com.membership.feature_membership.entity.TierCriteria;
import com.membership.feature_membership.enums.CriteriaType;
import com.membership.feature_order.repository.UserOrderRepository;
import org.springframework.stereotype.Component;

/** Checks if a user placed enough orders within the evaluation window to meet a tier criterion. */
@Component
class OrderCountStrategy implements TierEvaluationStrategy {

    private final UserOrderRepository orderRepository;

    OrderCountStrategy(UserOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public CriteriaType criteriaType() {
        return CriteriaType.ORDER_COUNT;
    }

    /**
     * Returns true when the user's order count since the window start meets or exceeds
     * the threshold value in the criterion.
     *
     * @param userId   user being evaluated
     * @param criteria criterion holding the required order count and optional period
     * @return true if the user qualifies
     */
    @Override
    public boolean evaluate(Long userId, TierCriteria criteria) {
        long required = Long.parseLong(criteria.getThresholdValue());
        return orderRepository.countByUserIdSince(userId, evaluationWindowStart(criteria.getEvaluationPeriodDays())) >= required;
    }
}
