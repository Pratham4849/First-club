package com.membership.feature_membership.service.impl;

import com.membership.feature_membership.dto.response.MembershipHistoryResponse;
import com.membership.feature_membership.factory.ResponseFactory;
import com.membership.feature_membership.history.MembershipAuditLogRepository;
import com.membership.feature_membership.service.MembershipHistoryService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
class MembershipHistoryServiceImpl implements MembershipHistoryService {

    private final MembershipAuditLogRepository auditLogRepository;
    private final ResponseFactory responseFactory;

    MembershipHistoryServiceImpl(MembershipAuditLogRepository auditLogRepository,
                                  ResponseFactory responseFactory) {
        this.auditLogRepository = auditLogRepository;
        this.responseFactory = responseFactory;
    }

    @Override
    public List<MembershipHistoryResponse> getHistoryForUser(Long userId) {
        return auditLogRepository.findByKeyUserId(userId).stream()
            .map(responseFactory::toHistoryResponse)
            .toList();
    }
}
