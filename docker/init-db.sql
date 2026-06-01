-- unleashdb is used by the Unleash feature flag service
CREATE DATABASE unleashdb;

-- ShedLock table for distributed scheduled job locking (membershipdb)
CREATE TABLE IF NOT EXISTS shedlock (
    name       VARCHAR(64)  NOT NULL,
    lock_until TIMESTAMP    NOT NULL,
    locked_at  TIMESTAMP    NOT NULL,
    locked_by  VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
);
