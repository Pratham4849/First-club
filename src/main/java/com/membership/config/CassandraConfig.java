package com.membership.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.cassandra.config.AbstractCassandraConfiguration;
import org.springframework.data.cassandra.config.SchemaAction;
import org.springframework.data.cassandra.core.cql.keyspace.CreateKeyspaceSpecification;
import org.springframework.data.cassandra.repository.config.EnableCassandraRepositories;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@EnableCassandraRepositories(basePackages = {
    "com.membership.feature_membership.history",
    "com.membership.feature_membership.cache",
    "com.membership.feature_membership.cohort"
})
class CassandraConfig extends AbstractCassandraConfiguration {

    @Value("${spring.cassandra.contact-points:localhost}")
    private String contactPoints;

    @Value("${spring.cassandra.port:9042}")
    private int port;

    @Value("${spring.cassandra.keyspace-name:membership_ks}")
    private String keyspace;

    @Value("${spring.cassandra.local-datacenter:datacenter1}")
    private String localDc;

    @Override
    protected String getKeyspaceName() {
        return keyspace;
    }

    @Override
    protected String getLocalDataCenter() {
        return localDc;
    }

    @Override
    public String getContactPoints() {
        return contactPoints;
    }

    @Override
    public int getPort() {
        return port;
    }

    @Override
    public SchemaAction getSchemaAction() {
        return SchemaAction.CREATE_IF_NOT_EXISTS;
    }

    @Override
    protected List<CreateKeyspaceSpecification> getKeyspaceCreations() {
        return List.of(
            CreateKeyspaceSpecification.createKeyspace(keyspace)
                .ifNotExists()
                .withSimpleReplication()
        );
    }

    @Override
    public String[] getEntityBasePackages() {
        return new String[]{
            "com.membership.feature_membership.history",
            "com.membership.feature_membership.cache",
            "com.membership.feature_membership.cohort"
        };
    }
}
