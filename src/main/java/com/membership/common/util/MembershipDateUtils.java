package com.membership.common.util;

import com.membership.feature_membership.entity.MembershipPlan;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Date/time helpers for membership start and end date calculations. */
public final class MembershipDateUtils {

    private MembershipDateUtils() {}

    /**
     * Computes a membership end date relative to now using the plan's duration.
     *
     * @param plan plan whose duration in days is used
     * @return computed end date
     */
    public static LocalDateTime computeEndDate(MembershipPlan plan) {
        return LocalDateTime.now().plusDays(plan.getDurationDays());
    }

    /**
     * Computes a membership end date relative to a given start time.
     *
     * @param plan plan whose duration in days is used
     * @param from start date to compute from
     * @return computed end date
     */
    public static LocalDateTime computeEndDate(MembershipPlan plan, LocalDateTime from) {
        return from.plusDays(plan.getDurationDays());
    }

    /**
     * Returns the number of whole days remaining until the membership expires, or 0 if already expired.
     *
     * @param endDate membership expiry date
     * @return days remaining, minimum 0
     */
    public static long computeDaysRemaining(LocalDateTime endDate) {
        return Math.max(0, ChronoUnit.DAYS.between(LocalDateTime.now(), endDate));
    }
}
