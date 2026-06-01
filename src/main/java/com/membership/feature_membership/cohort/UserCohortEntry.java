package com.membership.feature_membership.cohort;

import org.springframework.data.cassandra.core.mapping.PrimaryKey;
import org.springframework.data.cassandra.core.mapping.Table;

@Table("user_cohorts")
public class UserCohortEntry {

    @PrimaryKey
    private UserCohortEntryKey key;

    public UserCohortEntry() {}

    public UserCohortEntry(Long userId, String cohort) {
        this.key = new UserCohortEntryKey(userId, cohort);
    }

    public UserCohortEntryKey getKey() { return key; }
}
