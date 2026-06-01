package com.membership.feature_membership.repository;

import com.membership.common.constants.CacheConstants;
import com.membership.feature_membership.entity.MembershipTier;
import com.membership.feature_membership.enums.TierType;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MembershipTierRepository extends JpaRepository<MembershipTier, Long> {

    /** Finds a tier by its type. */
    Optional<MembershipTier> findByTierType(TierType tierType);

    /**
     * Returns all tiers with criteria eagerly loaded, sorted by rank descending.
     * Results are cached so bulk tier evaluation doesn't hit the DB once per user.
     *
     * @return ordered list of tiers with their criteria collections initialized
     */
    @Cacheable(CacheConstants.TIER_CRITERIA)
    @Query("SELECT DISTINCT t FROM MembershipTier t LEFT JOIN FETCH t.criteria ORDER BY t.sortOrder DESC")
    List<MembershipTier> findAllWithCriteriaOrderedByRank();

    /**
     * Returns all tiers with benefits eagerly loaded, sorted by rank descending.
     * Results are cached for catalog display.
     *
     * @return ordered list of tiers with their benefit collections initialized
     */
    @Query("SELECT DISTINCT t FROM MembershipTier t LEFT JOIN FETCH t.benefits ORDER BY t.sortOrder DESC")
    List<MembershipTier> findAllWithBenefitsOrderedByRank();
}
