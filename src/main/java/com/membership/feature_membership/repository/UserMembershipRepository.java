package com.membership.feature_membership.repository;

import com.membership.feature_membership.entity.UserMembership;
import com.membership.feature_membership.enums.MembershipStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserMembershipRepository extends JpaRepository<UserMembership, Long> {

    /**
     * Loads an active membership with a pessimistic write lock for mutation operations.
     *
     * @param userId user whose membership to lock
     * @return locked membership, or empty if none active
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM UserMembership m WHERE m.user.id = :userId AND m.status = 'ACTIVE'")
    Optional<UserMembership> findActiveByUserIdForUpdate(Long userId);

    /**
     * Loads an active membership with all associations eagerly fetched to avoid N+1 queries.
     *
     * @param userId user to look up
     * @return membership with plan, tier, and user loaded; empty if none active
     */
    @Query("SELECT m FROM UserMembership m JOIN FETCH m.plan JOIN FETCH m.tier JOIN FETCH m.user WHERE m.user.id = :userId AND m.status = 'ACTIVE'")
    Optional<UserMembership> findActiveWithPlanAndTier(Long userId);

    /** Returns true if the user has a membership in the given status. */
    boolean existsByUserIdAndStatus(Long userId, MembershipStatus status);

    /**
     * Returns memberships eligible for renewal — active, auto-renew on, expiring within the threshold.
     *
     * @param threshold upper bound for end date to include
     * @return list of memberships due for renewal
     */
    @Query("SELECT m FROM UserMembership m WHERE m.status = 'ACTIVE' AND m.autoRenew = true AND m.endDate <= :threshold")
    List<UserMembership> findDueForRenewal(LocalDateTime threshold);

    /**
     * Returns only user IDs for memberships due for renewal, avoiding full entity load.
     *
     * @param threshold upper bound for end date
     * @return list of user IDs
     */
    @Query("SELECT m.user.id FROM UserMembership m WHERE m.status = 'ACTIVE' AND m.autoRenew = true AND m.endDate <= :threshold")
    List<Long> findUserIdsDueForRenewal(LocalDateTime threshold);

    /** Returns memberships that have passed their end date but are still marked ACTIVE. */
    @Query("SELECT m FROM UserMembership m WHERE m.status = 'ACTIVE' AND m.endDate < :now")
    List<UserMembership> findExpired(LocalDateTime now);

    /** Returns all currently active memberships (full entities). */
    @Query("SELECT m FROM UserMembership m WHERE m.status = 'ACTIVE'")
    List<UserMembership> findAllActive();

    /**
     * Returns only user IDs of all active memberships — used by bulk tier evaluation to
     * avoid loading lazy associations.
     *
     * @return list of user IDs with active memberships
     */
    @Query("SELECT m.user.id FROM UserMembership m WHERE m.status = 'ACTIVE'")
    List<Long> findAllActiveUserIds();
}
