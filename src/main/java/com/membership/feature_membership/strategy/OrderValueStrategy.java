package com.membership.feature_membership.strategy;

import com.membership.feature_membership.entity.TierCriteria;
import com.membership.feature_membership.enums.CriteriaType;
import com.membership.feature_order.repository.UserOrderRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Checks if a user's total order spend within the evaluation window meets a tier criterion. */
@Component
class OrderValueStrategy implements TierEvaluationStrategy {

    private final UserOrderRepository orderRepository;

    OrderValueStrategy(UserOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public CriteriaType criteriaType() {
        return CriteriaType.ORDER_VALUE;
    }

    /**
     * Returns true when the user's summed order amount since the window start meets or exceeds
     * the threshold value in the criterion.
     *
     * @param userId   user being evaluated
     * @param criteria criterion holding the required spend amount and optional period
     * @return true if the user qualifies
     */
    @Override
    public boolean evaluate(Long userId, TierCriteria criteria) {
        BigDecimal required = new BigDecimal(criteria.getThresholdValue());
        BigDecimal actual = orderRepository.sumAmountByUserIdSince(userId, evaluationWindowStart(criteria.getEvaluationPeriodDays()));
        return actual != null && actual.compareTo(required) >= 0;
    }
}
