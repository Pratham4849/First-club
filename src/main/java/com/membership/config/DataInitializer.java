package com.membership.config;

import com.membership.feature_membership.cohort.UserCohortEntry;
import com.membership.feature_membership.cohort.UserCohortEntryRepository;
import com.membership.feature_membership.entity.MembershipPlan;
import com.membership.feature_membership.entity.MembershipTier;
import com.membership.feature_membership.entity.TierBenefit;
import com.membership.feature_membership.entity.TierCriteria;
import com.membership.feature_membership.enums.BenefitType;
import com.membership.feature_membership.enums.CriteriaType;
import com.membership.feature_membership.enums.PlanType;
import com.membership.feature_membership.enums.TierType;
import com.membership.feature_membership.repository.MembershipPlanRepository;
import com.membership.feature_membership.repository.MembershipTierRepository;
import com.membership.feature_user.entity.User;
import com.membership.feature_user.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
@Profile("dev")
class DataInitializer implements CommandLineRunner {

    private final MembershipPlanRepository planRepository;
    private final MembershipTierRepository tierRepository;
    private final UserRepository userRepository;
    private final UserCohortEntryRepository cohortRepository;

    DataInitializer(MembershipPlanRepository planRepository,
                    MembershipTierRepository tierRepository,
                    UserRepository userRepository,
                    UserCohortEntryRepository cohortRepository) {
        this.planRepository = planRepository;
        this.tierRepository = tierRepository;
        this.userRepository = userRepository;
        this.cohortRepository = cohortRepository;
    }

    @Override
    public void run(String... args) {
        if (planRepository.count() > 0) return;
        seedPlans();
        seedTiers();
        seedUsers();
    }

    private void seedPlans() {
        planRepository.saveAll(List.of(
            new MembershipPlan(PlanType.MONTHLY,   "Monthly",   new BigDecimal("9.99"),  30,  "Billed monthly"),
            new MembershipPlan(PlanType.QUARTERLY,  "Quarterly", new BigDecimal("24.99"), 90,  "Billed every 3 months"),
            new MembershipPlan(PlanType.YEARLY,     "Yearly",    new BigDecimal("89.99"), 365, "Billed annually")
        ));
    }

    private void seedTiers() {
        MembershipTier silver = new MembershipTier(TierType.SILVER, "Silver", "Entry level", 1, false);
        silver.getBenefits().add(new TierBenefit(silver, BenefitType.FREE_DELIVERY, "100", "Free delivery on orders over $100"));
        silver.getCriteria().add(new TierCriteria(silver, CriteriaType.ORDER_COUNT, "1", null));

        MembershipTier gold = new MembershipTier(TierType.GOLD, "Gold", "Mid tier with discounts", 2, false);
        gold.getBenefits().add(new TierBenefit(gold, BenefitType.FREE_DELIVERY, "50", "Free delivery on orders over $50"));
        gold.getBenefits().add(new TierBenefit(gold, BenefitType.DISCOUNT, "5", "5% discount on all orders"));
        gold.getCriteria().add(new TierCriteria(gold, CriteriaType.ORDER_COUNT, "10", 90));
        gold.getCriteria().add(new TierCriteria(gold, CriteriaType.ORDER_VALUE, "500", 90));

        MembershipTier platinum = new MembershipTier(TierType.PLATINUM, "Platinum", "Premium tier", 3, false);
        platinum.getBenefits().add(new TierBenefit(platinum, BenefitType.FREE_DELIVERY, "0", "Always free delivery"));
        platinum.getBenefits().add(new TierBenefit(platinum, BenefitType.DISCOUNT, "10", "10% discount on all orders"));
        platinum.getBenefits().add(new TierBenefit(platinum, BenefitType.PRIORITY_SUPPORT, null, "Priority customer support"));
        platinum.getCriteria().add(new TierCriteria(platinum, CriteriaType.ORDER_COUNT, "25", 90));
        platinum.getCriteria().add(new TierCriteria(platinum, CriteriaType.ORDER_VALUE, "2000", 90));
        platinum.getCriteria().add(new TierCriteria(platinum, CriteriaType.COHORT, "PREMIUM_CUSTOMER", null));

        tierRepository.saveAll(List.of(silver, gold, platinum));
    }

    private void seedUsers() {
        User alice = userRepository.save(new User("alice@example.com", "Alice"));
        User bob   = userRepository.save(new User("bob@example.com",   "Bob"));
        User carol = userRepository.save(new User("carol@example.com", "Carol"));

        cohortRepository.saveAll(List.of(
            new UserCohortEntry(bob.getId(),   "LOYAL"),
            new UserCohortEntry(carol.getId(), "PREMIUM_CUSTOMER")
        ));
    }
}
