package com.membership.feature_membership.cache;

import org.springframework.data.cassandra.repository.CassandraRepository;

public interface ActiveMembershipCacheRepository extends CassandraRepository<ActiveMembershipCache, Long> {}
