package com.membership.feature_membership.history;

import org.springframework.data.cassandra.repository.CassandraRepository;

import java.util.List;

public interface MembershipAuditLogRepository extends CassandraRepository<MembershipAuditLog, MembershipAuditLogKey> {
    List<MembershipAuditLog> findByKeyUserId(Long userId);
}
