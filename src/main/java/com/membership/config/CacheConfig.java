package com.membership.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.membership.common.constants.CacheConstants;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/** Configures Caffeine-backed in-process caches for catalog and tier data. */
@Configuration
@EnableCaching
class CacheConfig {

    @Bean
    CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(
            CacheConstants.TIER_CRITERIA,
            CacheConstants.MEMBERSHIP_PLANS,
            CacheConstants.MEMBERSHIP_TIERS
        );
        manager.setCaffeine(Caffeine.newBuilder()
            .maximumSize(500)
            .expireAfterWrite(10, TimeUnit.MINUTES)
        );
        return manager;
    }
}
