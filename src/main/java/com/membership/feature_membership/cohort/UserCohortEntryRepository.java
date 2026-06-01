package com.membership.feature_membership.cohort;

import org.springframework.data.cassandra.repository.CassandraRepository;

import java.util.List;
import java.util.Optional;

public interface UserCohortEntryRepository extends CassandraRepository<UserCohortEntry, UserCohortEntryKey> {
    List<UserCohortEntry> findByKeyUserId(Long userId);
    Optional<UserCohortEntry> findByKeyUserIdAndKeyCohort(Long userId, String cohort);
}
