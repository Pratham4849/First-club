package com.membership.feature_membership.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.membership.feature_membership.dto.response.UserMembershipResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.cassandra.core.CassandraTemplate;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipCacheServiceTest {

    @Mock ActiveMembershipCacheRepository cacheRepository;
    @Mock CassandraTemplate cassandraTemplate;
    @Mock ObjectMapper objectMapper;
    @Mock MeterRegistry meterRegistry;
    @Mock Counter hitCounter;
    @Mock Counter missCounter;

    private MembershipCacheService cacheService;
    private CircuitBreakerRegistry cbRegistry;

    @BeforeEach
    void setUp() {
        cbRegistry = CircuitBreakerRegistry.ofDefaults();
        when(meterRegistry.counter("membership.cache.hits")).thenReturn(hitCounter);
        when(meterRegistry.counter("membership.cache.misses")).thenReturn(missCounter);
        cacheService = new MembershipCacheService(cacheRepository, cassandraTemplate, objectMapper, 60L, cbRegistry, meterRegistry);
    }

    @Test
    void returnsEmptyWhenCacheEntryNotFound() {
        when(cacheRepository.findById(1L)).thenReturn(Optional.empty());

        Optional<UserMembershipResponse> result = cacheService.get(1L);

        assertThat(result).isEmpty();
        verify(missCounter).increment();
        verifyNoInteractions(hitCounter);
    }

    @Test
    void incrementsCacheHitCounter() throws Exception {
        String json = "{\"userId\":1}";
        ActiveMembershipCache entry = new ActiveMembershipCache(1L, json);
        UserMembershipResponse response = mock(UserMembershipResponse.class);
        when(cacheRepository.findById(1L)).thenReturn(Optional.of(entry));
        when(objectMapper.readValue(json, UserMembershipResponse.class)).thenReturn(response);

        Optional<UserMembershipResponse> result = cacheService.get(1L);

        assertThat(result).isPresent();
        verify(hitCounter).increment();
        verifyNoInteractions(missCounter);
    }

    @Test
    void incrementsCacheMissCounterWhenEntryAbsent() {
        when(cacheRepository.findById(99L)).thenReturn(Optional.empty());

        cacheService.get(99L);

        verify(missCounter).increment();
        verifyNoInteractions(hitCounter);
    }

    @Test
    void returnsEmptyWhenCassandraThrows() {
        when(cacheRepository.findById(any())).thenThrow(new RuntimeException("Cassandra unavailable"));

        Optional<UserMembershipResponse> result = cacheService.get(1L);

        assertThat(result).isEmpty();
        verify(missCounter).increment();
    }

    @Test
    void skipsPutWhenTtlIsNotPositive() throws Exception {
        UserMembershipResponse response = mock(UserMembershipResponse.class);
        when(objectMapper.writeValueAsString(response)).thenReturn("{}");

        // endDate in the past → ttl <= 0 → skip insert
        cacheService.put(1L, response, LocalDateTime.now().minusDays(1));

        verifyNoInteractions(cassandraTemplate);
    }

    @Test
    void skipsPutWhenSerializationFails() throws Exception {
        UserMembershipResponse response = mock(UserMembershipResponse.class);
        when(objectMapper.writeValueAsString(response)).thenThrow(new com.fasterxml.jackson.core.JsonProcessingException("bad") {});

        cacheService.put(1L, response, LocalDateTime.now().plusDays(30));

        verifyNoInteractions(cassandraTemplate);
    }

    @Test
    void openCircuitBreakerTreatsGetAsMiss() {
        CircuitBreaker cb = cbRegistry.circuitBreaker("cassandra");
        cb.transitionToOpenState();

        Optional<UserMembershipResponse> result = cacheService.get(1L);

        assertThat(result).isEmpty();
        verify(missCounter).increment();
        verifyNoInteractions(cacheRepository);
    }
}
