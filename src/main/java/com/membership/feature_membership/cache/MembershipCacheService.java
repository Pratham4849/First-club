package com.membership.feature_membership.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.membership.common.constants.CircuitBreakerConstants;
import com.membership.common.constants.MetricConstants;
import com.membership.feature_membership.dto.response.UserMembershipResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.cassandra.core.CassandraTemplate;
import org.springframework.data.cassandra.core.InsertOptions;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/** Cassandra-backed membership cache with circuit breaker protection and hit/miss metrics. */
@Slf4j
@Service
public class MembershipCacheService {

    private final ActiveMembershipCacheRepository cacheRepository;
    private final CassandraTemplate cassandraTemplate;
    private final ObjectMapper objectMapper;
    private final long ttlBufferSeconds;
    private final CircuitBreaker cassandraCB;
    private final Counter cacheHits;
    private final Counter cacheMisses;

    MembershipCacheService(ActiveMembershipCacheRepository cacheRepository,
                           CassandraTemplate cassandraTemplate,
                           ObjectMapper objectMapper,
                           @Value("${membership.cache.ttl-buffer-seconds:60}") long ttlBufferSeconds,
                           CircuitBreakerRegistry cbRegistry,
                           MeterRegistry meterRegistry) {
        this.cacheRepository = cacheRepository;
        this.cassandraTemplate = cassandraTemplate;
        this.objectMapper = objectMapper;
        this.ttlBufferSeconds = ttlBufferSeconds;
        this.cassandraCB = cbRegistry.circuitBreaker(CircuitBreakerConstants.CASSANDRA);
        this.cacheHits = meterRegistry.counter(MetricConstants.CACHE_HITS);
        this.cacheMisses = meterRegistry.counter(MetricConstants.CACHE_MISSES);
    }

    /**
     * Retrieves the cached membership for a user. Returns empty on a cache miss or circuit open.
     *
     * @param userId user to look up
     * @return cached membership, or empty if not found or Cassandra is unavailable
     */
    public Optional<UserMembershipResponse> get(Long userId) {
        try {
            Optional<UserMembershipResponse> result = CircuitBreaker.decorateSupplier(cassandraCB,
                () -> cacheRepository.findById(userId).map(e -> deserialize(e.getMembershipJson()))
            ).get();
            if (result.isPresent()) cacheHits.increment();
            else cacheMisses.increment();
            return result;
        } catch (Exception e) {
            log.warn("Cassandra circuit open — cache.get userId={} treated as miss: {}", userId, e.getMessage());
            cacheMisses.increment();
            return Optional.empty();
        }
    }

    /**
     * Caches a membership response with a TTL derived from the membership end date.
     * Skips silently if the end date is already past or Cassandra is unavailable.
     *
     * @param userId   user the membership belongs to
     * @param response membership data to cache
     * @param endDate  membership expiry used to compute the Cassandra TTL
     */
    public void put(Long userId, UserMembershipResponse response, LocalDateTime endDate) {
        String json = serialize(response);
        if (json == null) return;

        long ttlSeconds = computeTtl(endDate);
        if (ttlSeconds <= 0) return;

        try {
            ActiveMembershipCache entry = new ActiveMembershipCache(userId, json);
            CircuitBreaker.decorateRunnable(cassandraCB,
                () -> cassandraTemplate.insert(entry, InsertOptions.builder().ttl(Duration.ofSeconds(ttlSeconds)).build())
            ).run();
        } catch (Exception e) {
            log.warn("Cassandra circuit open — skipping cache.put for userId={}: {}", userId, e.getMessage());
        }
    }

    /**
     * Removes the cached membership for a user. If Cassandra is unavailable the TTL will
     * expire the entry naturally.
     *
     * @param userId user whose cache entry should be removed
     */
    public void evict(Long userId) {
        try {
            CircuitBreaker.decorateRunnable(cassandraCB, () -> cacheRepository.deleteById(userId)).run();
        } catch (Exception e) {
            log.warn("Cassandra circuit open — skipping cache.evict for userId={} (TTL will expire entry): {}", userId, e.getMessage());
        }
    }

    private long computeTtl(LocalDateTime endDate) {
        long secondsUntilEnd = endDate.toEpochSecond(ZoneOffset.UTC) - Instant.now().getEpochSecond();
        return Math.max(0, secondsUntilEnd - ttlBufferSeconds);
    }

    private String serialize(UserMembershipResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private UserMembershipResponse deserialize(String json) {
        try {
            return objectMapper.readValue(json, UserMembershipResponse.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
