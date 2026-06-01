package com.membership.feature_membership.cache;

import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;

@Table("active_membership_cache")
public class ActiveMembershipCache {

    @PrimaryKey("user_id")
    private Long userId;

    @Column("membership_json")
    private String membershipJson;

    public ActiveMembershipCache() {}

    public ActiveMembershipCache(Long userId, String membershipJson) {
        this.userId = userId;
        this.membershipJson = membershipJson;
    }

    public Long getUserId() { return userId; }
    public String getMembershipJson() { return membershipJson; }
}
