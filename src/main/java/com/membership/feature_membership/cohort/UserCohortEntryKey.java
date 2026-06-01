package com.membership.feature_membership.cohort;

import org.springframework.data.cassandra.core.cql.PrimaryKeyType;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyClass;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyColumn;

import java.io.Serializable;

@PrimaryKeyClass
public class UserCohortEntryKey implements Serializable {

    @PrimaryKeyColumn(name = "user_id", ordinal = 0, type = PrimaryKeyType.PARTITIONED)
    private Long userId;

    @PrimaryKeyColumn(name = "cohort", ordinal = 1, type = PrimaryKeyType.CLUSTERED)
    private String cohort;

    public UserCohortEntryKey() {}

    public UserCohortEntryKey(Long userId, String cohort) {
        this.userId = userId;
        this.cohort = cohort;
    }

    public Long getUserId() { return userId; }
    public String getCohort() { return cohort; }
}
